import { useState } from 'react';
import { Link } from 'react-router-dom';
import toast from 'react-hot-toast';
import { ArrowLeft, UserPlus, MailCheck, AlertTriangle, CheckCircle2, ChevronRight } from 'lucide-react';
import { ROLE_CARDS } from '../utils/roles';
import { ROLE_LABELS } from '../context/AuthContext';
import { authApi, showError } from '../services/api';
import AuthShell, { inputCls, labelCls, primaryBtnCls } from '../components/AuthShell';

// Admin accounts are created by an existing administrator, never by
// self-registration — so the Admin card is deliberately not offered here.
// Login still offers all four roles (see Login.jsx / ROLE_CARDS).
const REGISTER_ROLES = ROLE_CARDS.filter((r) => r.value !== 'ADMIN');

export default function Register() {
  const [selectedRole, setSelectedRole] = useState(null);
  const [form, setForm] = useState({ fullName: '', email: '', password: '', confirmPassword: '', company: '' });
  const [error, setError] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  // Outcome reported by the backend — never assumed. Set only on success.
  const [outcome, setOutcome] = useState(null); // { message, data }
  const [resending, setResending] = useState(false);
  const [resent, setResent] = useState(false);

  const roleCard = REGISTER_ROLES.find((r) => r.value === selectedRole) || null;
  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });

  const pickRole = (value) => {
    setSelectedRole(value);
    setError(null);
    setOutcome(null);
    setResent(false);
  };

  const backToRoles = () => {
    setSelectedRole(null);
    setError(null);
    setOutcome(null);
    setResent(false);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!form.fullName.trim() || !form.email.trim() || !form.password || !form.confirmPassword) {
      setError('Fill in all required fields.');
      return;
    }
    if (form.password !== form.confirmPassword) {
      setError('Passwords do not match.');
      return;
    }
    if (form.password.length < 8) {
      setError('Password must be at least 8 characters.');
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const payload = {
        fullName: form.fullName.trim(),
        email: form.email.trim(),
        password: form.password,
        confirmPassword: form.confirmPassword,
        role: selectedRole,
      };
      if (selectedRole === 'CONTRACTOR' && form.company.trim()) payload.company = form.company.trim();
      const data = await authApi.register(payload);
      // The backend decides the outcome: pending verification, pending admin
      // approval, or (for non-admin roles, if configured) active. Show what
      // it actually returned — never a fabricated success.
      setOutcome({ message: data?.message, data });
    } catch (err) {
      const msg = err?.backendMessage || err?.message || 'Registration failed';
      setError(msg);
      showError(err, 'Registration failed');
    } finally {
      setSubmitting(false);
    }
  };

  const resendVerification = async () => {
    setResending(true);
    try {
      const data = await authApi.resendVerification(form.email.trim());
      setResent(true);
      toast.success(data?.message || 'Verification email sent — check your inbox');
    } catch (err) {
      showError(err, 'Could not resend the verification email');
    } finally {
      setResending(false);
    }
  };

  // --- outcome view: what the server actually said -------------------------
  if (outcome) {
    const d = outcome.data || {};
    const status = String(d.status || d.approvalStatus || '').toUpperCase();
    const verified = d.emailVerified ?? d.verified;
    const approved = d.approved;
    const needsVerification = verified === false || /verif/i.test(outcome.message || '') || status.includes('PENDING');
    const needsApproval =
      approved === false || /approv/i.test(outcome.message || '') || status.includes('PENDING');
    return (
      <AuthShell
        title="Account created"
        subtitle={`Your ${ROLE_LABELS[selectedRole] || roleCard?.label} account request was received.`}
        footer={
          <>
            Already verified?{' '}
            <Link to="/login" className="font-semibold text-teal-700 hover:underline">
              Sign in
            </Link>
          </>
        }
      >
        <div className="flex items-start gap-3 rounded-md border border-teal-200 bg-teal-50 px-4 py-4">
          <CheckCircle2 size={20} className="mt-0.5 shrink-0 text-teal-600" />
          <div className="text-sm text-teal-900">
            {outcome.message && <p className="font-semibold">{outcome.message}</p>}
            <ul className="mt-2 list-disc space-y-1 pl-4 text-teal-800">
              {needsVerification && (
                <li>
                  <strong>Verify your email:</strong> we sent a verification link to{' '}
                  <span className="font-semibold">{form.email.trim()}</span>. Your account stays
                  pending until you click it.
                </li>
              )}
              {needsApproval && (
                <li>
                  <strong>Admin approval required:</strong> an administrator must approve this
                  account before you can sign in.
                </li>
              )}
              {!needsVerification && !needsApproval && (
                <li>You can now sign in with your new account.</li>
              )}
            </ul>
          </div>
        </div>
        {needsVerification && (
          <button
            type="button"
            onClick={resendVerification}
            disabled={resending || resent}
            className="mt-4 inline-flex items-center gap-2 rounded-md border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-60"
          >
            <MailCheck size={16} />
            {resent ? 'Verification email sent' : resending ? 'Sending…' : 'Resend verification email'}
          </button>
        )}
        <Link
          to="/login"
          className="mt-4 flex items-center justify-center gap-2 rounded-md bg-teal-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-teal-700"
        >
          Go to sign in
        </Link>
      </AuthShell>
    );
  }

  // --- role picker -----------------------------------------------------------
  if (!roleCard) {
    return (
      <AuthShell
        title="Create your account"
        subtitle="Choose the role for your new RoadFlow account. Admin accounts are created by an existing administrator."
        footer={
          <>
            Already have an account?{' '}
            <Link to="/login" className="font-semibold text-teal-700 hover:underline">
              Sign in
            </Link>
          </>
        }
      >
        <div className="divide-y divide-slate-200 overflow-hidden rounded-md border border-slate-200 bg-white shadow-card">
          {REGISTER_ROLES.map(({ value, label, icon: Icon, description }) => (
            <button
              key={value}
              type="button"
              onClick={() => pickRole(value)}
              className="flex w-full items-center gap-3.5 px-4 py-3.5 text-left transition hover:bg-slate-50 focus:outline-none focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-teal-600/40"
            >
              <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-md bg-navy text-teal-300">
                <Icon size={18} />
              </span>
              <span className="min-w-0 flex-1">
                <span className="block text-sm font-semibold text-navy">Create {label} account</span>
                <span className="block truncate text-[13px] text-slate-500">{description}</span>
              </span>
              <ChevronRight size={16} className="shrink-0 text-slate-400" />
            </button>
          ))}
        </div>
      </AuthShell>
    );
  }

  // --- role form -------------------------------------------------------------
  return (
    <AuthShell
      title={`Create ${ROLE_LABELS[selectedRole] || roleCard.label} account`}
      subtitle={roleCard.description}
      footer={
        <>
          Already have an account?{' '}
          <Link to="/login" className="font-semibold text-teal-700 hover:underline">
            Sign in
          </Link>
        </>
      }
    >
      <button
        type="button"
        onClick={backToRoles}
        className="mb-5 inline-flex items-center gap-1.5 text-sm font-semibold text-slate-500 hover:text-navy"
      >
        <ArrowLeft size={16} /> All roles
      </button>

      {error && (
        <div className="mb-4 flex items-start gap-2.5 rounded-md border border-red-200 bg-red-50 px-3.5 py-3 text-sm text-red-800" role="alert">
          <AlertTriangle size={18} className="mt-0.5 shrink-0 text-red-500" />
          <p className="break-words">{error}</p>
        </div>
      )}

      <form onSubmit={handleSubmit} className="space-y-4">
        <div>
          <label htmlFor="fullName" className={labelCls}>Full name *</label>
          <input id="fullName" value={form.fullName} onChange={set('fullName')} autoComplete="name" placeholder="e.g. Arjun Mehta" className={inputCls} />
        </div>
        <div>
          <label htmlFor="email" className={labelCls}>Email address *</label>
          <input id="email" type="email" value={form.email} onChange={set('email')} autoComplete="email" placeholder="you@company.com" className={inputCls} />
        </div>
        {selectedRole === 'CONTRACTOR' && (
          <div>
            <label htmlFor="company" className={labelCls}>Company</label>
            <input id="company" value={form.company} onChange={set('company')} autoComplete="organization" placeholder="e.g. Apex Infra" className={inputCls} />
          </div>
        )}
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="password" className={labelCls}>Password *</label>
            <input id="password" type="password" value={form.password} onChange={set('password')} autoComplete="new-password" placeholder="••••••••" className={inputCls} />
            <p className="mt-1.5 text-xs text-slate-500">At least 8 characters.</p>
          </div>
          <div>
            <label htmlFor="confirmPassword" className={labelCls}>Confirm password *</label>
            <input id="confirmPassword" type="password" value={form.confirmPassword} onChange={set('confirmPassword')} autoComplete="new-password" placeholder="••••••••" className={inputCls} />
            <p className="mt-1.5 text-xs text-slate-500">Repeat your password.</p>
          </div>
        </div>
        <button type="submit" disabled={submitting} className={primaryBtnCls}>
          <UserPlus size={16} />
          {submitting ? 'Creating account…' : `Create ${ROLE_LABELS[selectedRole] || roleCard.label} account`}
        </button>
      </form>
    </AuthShell>
  );
}
