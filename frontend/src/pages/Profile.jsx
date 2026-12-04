import { useEffect, useState } from 'react';
import toast from 'react-hot-toast';
import { UserCircle, KeyRound, CheckCircle2, Clock, AlertTriangle } from 'lucide-react';
import { profileApi, authApi, showError } from '../services/api';
import { useAuth, ROLE_LABELS } from '../context/AuthContext';
import { displayName } from '../utils/dto';
import { Spinner, ErrorState } from '../components/ui';

const inputCls =
  'w-full rounded-lg border border-slate-300 bg-white px-3.5 py-2.5 text-sm text-navy outline-none focus:border-teal-500 focus:ring-2 focus:ring-teal-500/30';
const labelCls = 'mb-1 block text-sm font-semibold text-slate-700';

function statusBadge(profile) {
  const verified = profile.emailVerified ?? profile.verified;
  const approved = profile.approved;
  const status = String(profile.status || profile.approvalStatus || '').toUpperCase();
  if (approved === false || status.includes('PENDING') || status.includes('REJECT')) {
    return (
      <span className="inline-flex items-center gap-1.5 rounded-full bg-amber-100 px-2.5 py-0.5 text-xs font-semibold text-amber-800 ring-1 ring-inset ring-amber-300">
        <Clock size={13} /> Pending approval
      </span>
    );
  }
  if (verified === false) {
    return (
      <span className="inline-flex items-center gap-1.5 rounded-full bg-amber-100 px-2.5 py-0.5 text-xs font-semibold text-amber-800 ring-1 ring-inset ring-amber-300">
        <Clock size={13} /> Email not verified
      </span>
    );
  }
  return (
    <span className="inline-flex items-center gap-1.5 rounded-full bg-emerald-100 px-2.5 py-0.5 text-xs font-semibold text-emerald-800 ring-1 ring-inset ring-emerald-300">
      <CheckCircle2 size={13} /> Active
    </span>
  );
}

export default function Profile() {
  const { user, refreshUser } = useAuth();
  const [profile, setProfile] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const [form, setForm] = useState({ fullName: '', company: '' });
  const [saving, setSaving] = useState(false);

  const [pw, setPw] = useState({ oldPassword: '', newPassword: '', confirmPassword: '' });
  const [pwError, setPwError] = useState(null);
  const [pwSaving, setPwSaving] = useState(false);

  const [resending, setResending] = useState(false);
  const [resent, setResent] = useState(false);

  const load = () => {
    setLoading(true);
    setError(null);
    // GET /api/profile/me; fall back to the session user if the endpoint
    // has no extra fields (profile still renders from the auth record).
    profileApi
      .me()
      .then((data) => {
        const p = data?.user || data || {};
        setProfile(p);
        setForm({ fullName: p.fullName || p.name || '', company: p.company || '' });
      })
      .catch((err) => {
        if (user) {
          setProfile(user);
          setForm({ fullName: user.fullName || user.name || '', company: user.company || '' });
          setError(null);
        } else {
          setError(err.backendMessage || err.message);
        }
      })
      .finally(() => setLoading(false));
  };

  useEffect(load, []); // eslint-disable-line react-hooks/exhaustive-deps

  const saveProfile = async (e) => {
    e.preventDefault();
    if (!form.fullName.trim()) {
      toast.error('Full name is required');
      return;
    }
    setSaving(true);
    try {
      const updated = await profileApi.update({
        fullName: form.fullName.trim(),
        company: form.company.trim() || undefined,
      });
      const p = updated?.user || updated || {};
      setProfile((prev) => ({ ...prev, ...p }));
      refreshUser(p);
      toast.success('Profile updated');
    } catch (err) {
      showError(err, 'Could not update your profile');
    } finally {
      setSaving(false);
    }
  };

  const changePassword = async (e) => {
    e.preventDefault();
    if (!pw.oldPassword || !pw.newPassword || !pw.confirmPassword) {
      setPwError('Fill in all three password fields.');
      return;
    }
    if (pw.newPassword !== pw.confirmPassword) {
      setPwError('New passwords do not match.');
      return;
    }
    if (pw.newPassword.length < 8) {
      setPwError('New password must be at least 8 characters.');
      return;
    }
    if (pw.newPassword === pw.oldPassword) {
      setPwError('New password must be different from the current one.');
      return;
    }
    setPwSaving(true);
    setPwError(null);
    try {
      await authApi.changePassword({
        oldPassword: pw.oldPassword,
        newPassword: pw.newPassword,
        confirmPassword: pw.confirmPassword,
      });
      setPw({ oldPassword: '', newPassword: '', confirmPassword: '' });
      toast.success('Password changed');
    } catch (err) {
      // Backend validates the old password — show its message verbatim.
      const msg = err?.backendMessage || err?.message || 'Could not change your password';
      setPwError(msg);
      showError(err, 'Could not change your password');
    } finally {
      setPwSaving(false);
    }
  };

  const resendVerification = async () => {
    if (!profile?.email) return;
    setResending(true);
    try {
      const data = await authApi.resendVerification(profile.email);
      setResent(true);
      toast.success(data?.message || 'Verification email sent — check your inbox');
    } catch (err) {
      showError(err, 'Could not resend the verification email');
    } finally {
      setResending(false);
    }
  };

  if (loading) return <Spinner label="Loading your profile…" />;
  if (error) return <ErrorState message={error} onRetry={load} />;
  if (!profile) return <ErrorState message="Could not load your profile." onRetry={load} />;

  const verified = profile.emailVerified ?? profile.verified;
  const role = profile.role || user?.role;

  return (
    <div className="space-y-5">
      <div>
        <h1 className="flex items-center gap-2 text-2xl font-extrabold tracking-tight text-navy">
          <UserCircle className="text-teal-600" /> My Profile
        </h1>
        <p className="mt-1 text-sm text-slate-500">Your account details. Role and email can only be changed by an administrator.</p>
      </div>

      {/* Account info */}
      <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div className="flex items-center gap-4">
            <span className="flex h-14 w-14 items-center justify-center rounded-full bg-navy text-xl font-bold text-white">
              {displayName(profile).charAt(0).toUpperCase()}
            </span>
            <div>
              <p className="text-lg font-bold text-navy">{displayName(profile)}</p>
              <p className="text-sm text-slate-500">{profile.email}</p>
            </div>
          </div>
          {statusBadge(profile)}
        </div>
        <dl className="mt-5 grid grid-cols-1 gap-4 border-t border-slate-100 pt-4 sm:grid-cols-3">
          <div>
            <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Assigned role</dt>
            <dd className="mt-1 text-sm font-semibold text-navy">{ROLE_LABELS[role] || role || '—'}</dd>
          </div>
          <div>
            <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Email verified</dt>
            <dd className="mt-1 text-sm font-semibold text-navy">
              {verified === undefined ? '—' : verified ? 'Yes' : 'No'}
            </dd>
          </div>
          <div>
            <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Company</dt>
            <dd className="mt-1 text-sm font-semibold text-navy">{profile.company || '—'}</dd>
          </div>
        </dl>
        {verified === false && (
          <div className="mt-4 flex flex-wrap items-center gap-3 rounded-lg border border-amber-200 bg-amber-50 px-3.5 py-3 text-sm text-amber-800">
            <AlertTriangle size={16} className="shrink-0" />
            <span>Your email is not verified yet — some actions may be unavailable until you verify it.</span>
            <button
              type="button"
              onClick={resendVerification}
              disabled={resending || resent}
              className="ml-auto rounded-lg bg-amber-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-amber-700 disabled:opacity-60"
            >
              {resent ? 'Verification email sent' : resending ? 'Sending…' : 'Resend verification email'}
            </button>
          </div>
        )}
      </div>

      <div className="grid gap-5 lg:grid-cols-2">
        {/* Edit permitted fields */}
        <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
          <h2 className="text-base font-bold text-navy">Edit profile</h2>
          <p className="mt-0.5 text-sm text-slate-500">
            You can change your name and company. Your role and email address are managed by an administrator.
          </p>
          <form onSubmit={saveProfile} className="mt-4 space-y-4">
            <div>
              <label htmlFor="fullName" className={labelCls}>Full name *</label>
              <input id="fullName" value={form.fullName} onChange={(e) => setForm({ ...form, fullName: e.target.value })} className={inputCls} />
            </div>
            <div>
              <label htmlFor="company" className={labelCls}>Company</label>
              <input id="company" value={form.company} onChange={(e) => setForm({ ...form, company: e.target.value })} placeholder="e.g. Apex Infra" className={inputCls} />
            </div>
            <div>
              <label className={labelCls}>Email address</label>
              <input value={profile.email || ''} disabled className="w-full cursor-not-allowed rounded-lg border border-slate-200 bg-slate-50 px-3.5 py-2.5 text-sm text-slate-500" />
              <p className="mt-1 text-xs text-slate-400">Email cannot be changed here — ask an administrator.</p>
            </div>
            <div>
              <label className={labelCls}>Role</label>
              <input value={ROLE_LABELS[role] || role || ''} disabled className="w-full cursor-not-allowed rounded-lg border border-slate-200 bg-slate-50 px-3.5 py-2.5 text-sm text-slate-500" />
              <p className="mt-1 text-xs text-slate-400">Role changes are admin-only.</p>
            </div>
            <button type="submit" disabled={saving} className="rounded-lg bg-teal-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-teal-700 disabled:opacity-60">
              {saving ? 'Saving…' : 'Save changes'}
            </button>
          </form>
        </div>

        {/* Change password */}
        <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
          <h2 className="flex items-center gap-2 text-base font-bold text-navy">
            <KeyRound size={18} className="text-teal-600" /> Change password
          </h2>
          <p className="mt-0.5 text-sm text-slate-500">
            Enter your current password to confirm it&apos;s you, then choose a new one.
          </p>
          {pwError && (
            <div className="mt-4 flex items-start gap-2.5 rounded-lg border border-red-200 bg-red-50 px-3.5 py-3 text-sm text-red-800" role="alert">
              <AlertTriangle size={18} className="mt-0.5 shrink-0 text-red-500" />
              <p className="break-words">{pwError}</p>
            </div>
          )}
          <form onSubmit={changePassword} className="mt-4 space-y-4">
            <div>
              <label htmlFor="oldPassword" className={labelCls}>Current password *</label>
              <input id="oldPassword" type="password" value={pw.oldPassword} onChange={(e) => setPw({ ...pw, oldPassword: e.target.value })} autoComplete="current-password" className={inputCls} />
            </div>
            <div>
              <label htmlFor="newPassword" className={labelCls}>New password *</label>
              <input id="newPassword" type="password" value={pw.newPassword} onChange={(e) => setPw({ ...pw, newPassword: e.target.value })} autoComplete="new-password" placeholder="At least 8 characters" className={inputCls} />
            </div>
            <div>
              <label htmlFor="confirmPassword" className={labelCls}>Confirm new password *</label>
              <input id="confirmPassword" type="password" value={pw.confirmPassword} onChange={(e) => setPw({ ...pw, confirmPassword: e.target.value })} autoComplete="new-password" placeholder="Repeat your new password" className={inputCls} />
            </div>
            <button type="submit" disabled={pwSaving} className="rounded-lg bg-teal-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-teal-700 disabled:opacity-60">
              {pwSaving ? 'Changing…' : 'Change password'}
            </button>
          </form>
        </div>
      </div>
    </div>
  );
}
