import { useState } from 'react';
import { Link } from 'react-router-dom';
import toast from 'react-hot-toast';
import { Mail, AlertTriangle, CheckCircle2 } from 'lucide-react';
import { authApi, showError } from '../services/api';
import AuthShell, { inputCls, labelCls, primaryBtnCls } from '../components/AuthShell';

export default function ForgotPassword() {
  const [email, setEmail] = useState('');
  const [error, setError] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  // Set only from the real backend response — never assumed.
  const [sent, setSent] = useState(null); // { message }

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!email.trim()) {
      setError('Enter your email address.');
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const data = await authApi.forgotPassword(email.trim());
      setSent({ message: data?.message });
      toast.success('Password reset email requested');
    } catch (err) {
      const msg = err?.backendMessage || err?.message || 'Could not send the reset email';
      setError(msg);
      showError(err, 'Could not send the reset email');
    } finally {
      setSubmitting(false);
    }
  };

  if (sent) {
    return (
      <AuthShell
        title="Check your inbox"
        subtitle="If an account exists for that email, a password reset link is on its way."
        footer={
          <>
            Didn&apos;t get it?{' '}
            <button type="button" onClick={() => setSent(null)} className="font-semibold text-teal-700 hover:underline">
              Try again
            </button>
            {' · '}
            <Link to="/login" className="font-semibold text-teal-700 hover:underline">Back to sign in</Link>
          </>
        }
      >
        <div className="flex items-start gap-3 rounded-xl border border-teal-200 bg-teal-50 px-4 py-4">
          <CheckCircle2 size={20} className="mt-0.5 shrink-0 text-teal-600" />
          <div className="text-sm text-teal-900">
            {sent.message && <p className="font-semibold">{sent.message}</p>}
            <p className={!sent.message ? '' : 'mt-1'}>
              A reset link was requested for <span className="font-semibold">{email.trim()}</span>.
              The link expires after a limited time — use it promptly. If you don&apos;t see the
              email, check your spam folder.
            </p>
          </div>
        </div>
      </AuthShell>
    );
  }

  return (
    <AuthShell
      title="Forgot your password?"
      subtitle="Enter the email address for your RoadFlow account and we will send you a link to reset your password."
    >
      {error && (
        <div className="mb-4 flex items-start gap-2.5 rounded-lg border border-red-200 bg-red-50 px-3.5 py-3 text-sm text-red-800" role="alert">
          <AlertTriangle size={18} className="mt-0.5 shrink-0 text-red-500" />
          <p className="break-words">{error}</p>
        </div>
      )}
      <form onSubmit={handleSubmit} className="space-y-4">
        <div>
          <label htmlFor="email" className={labelCls}>Email address *</label>
          <input
            id="email"
            type="email"
            autoComplete="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="you@roadflow.in"
            className={inputCls}
          />
        </div>
        <button type="submit" disabled={submitting} className={primaryBtnCls}>
          <Mail size={16} />
          {submitting ? 'Sending…' : 'Send reset link'}
        </button>
      </form>
    </AuthShell>
  );
}
