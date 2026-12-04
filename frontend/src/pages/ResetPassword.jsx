import { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import toast from 'react-hot-toast';
import { KeyRound, AlertTriangle, CheckCircle2 } from 'lucide-react';
import { authApi, showError } from '../services/api';
import AuthShell, { inputCls, labelCls, primaryBtnCls } from '../components/AuthShell';

export default function ResetPassword() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token') || '';
  const [form, setForm] = useState({ newPassword: '', confirmPassword: '' });
  const [error, setError] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [done, setDone] = useState(null); // { message } — set only on real success

  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!form.newPassword || !form.confirmPassword) {
      setError('Enter and confirm your new password.');
      return;
    }
    if (form.newPassword !== form.confirmPassword) {
      setError('Passwords do not match.');
      return;
    }
    if (form.newPassword.length < 8) {
      setError('Password must be at least 8 characters.');
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const data = await authApi.resetPassword({
        token,
        newPassword: form.newPassword,
        confirmPassword: form.confirmPassword,
      });
      setDone({ message: data?.message });
      toast.success('Password reset');
    } catch (err) {
      const msg = err?.backendMessage || err?.message || 'Could not reset your password';
      setError(msg);
      showError(err, 'Could not reset your password');
    } finally {
      setSubmitting(false);
    }
  };

  if (!token) {
    return (
      <AuthShell
        title="Reset link missing"
        subtitle="This page needs a reset token from the link in your email."
        footer={
          <>
            <Link to="/forgot-password" className="font-semibold text-teal-700 hover:underline">
              Request a new reset link
            </Link>
            {' · '}
            <Link to="/login" className="font-semibold text-teal-700 hover:underline">Back to sign in</Link>
          </>
        }
      >
        <div className="flex items-start gap-3 rounded-xl border border-amber-200 bg-amber-50 px-4 py-4">
          <AlertTriangle size={20} className="mt-0.5 shrink-0 text-amber-600" />
          <p className="text-sm text-amber-800">
            No reset token was found in the URL. Open the reset link from your email again, or
            request a fresh one — reset links expire.
          </p>
        </div>
      </AuthShell>
    );
  }

  if (done) {
    return (
      <AuthShell
        title="Password reset"
        subtitle="Your password has been changed."
        footer={
          <Link to="/login" className="font-semibold text-teal-700 hover:underline">
            Sign in with your new password →
          </Link>
        }
      >
        <div className="flex items-start gap-3 rounded-xl border border-teal-200 bg-teal-50 px-4 py-4">
          <CheckCircle2 size={20} className="mt-0.5 shrink-0 text-teal-600" />
          <div className="text-sm text-teal-900">
            {done.message && <p className="font-semibold">{done.message}</p>}
            <p className={!done.message ? '' : 'mt-1'}>
              Your password was reset successfully. You can now sign in with your new password.
            </p>
          </div>
        </div>
        <Link
          to="/login"
          className="mt-4 flex items-center justify-center gap-2 rounded-lg bg-teal-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-teal-700"
        >
          Go to sign in
        </Link>
      </AuthShell>
    );
  }

  return (
    <AuthShell
      title="Set a new password"
      subtitle="Choose a new password for your RoadFlow account."
    >
      {error && (
        <div className="mb-4 flex items-start gap-2.5 rounded-lg border border-red-200 bg-red-50 px-3.5 py-3 text-sm text-red-800" role="alert">
          <AlertTriangle size={18} className="mt-0.5 shrink-0 text-red-500" />
          <p className="break-words">{error}</p>
        </div>
      )}
      <form onSubmit={handleSubmit} className="space-y-4">
        <div>
          <label htmlFor="newPassword" className={labelCls}>New password *</label>
          <input id="newPassword" type="password" value={form.newPassword} onChange={set('newPassword')} autoComplete="new-password" placeholder="At least 8 characters" className={inputCls} />
        </div>
        <div>
          <label htmlFor="confirmPassword" className={labelCls}>Confirm new password *</label>
          <input id="confirmPassword" type="password" value={form.confirmPassword} onChange={set('confirmPassword')} autoComplete="new-password" placeholder="Repeat your new password" className={inputCls} />
        </div>
        <button type="submit" disabled={submitting} className={primaryBtnCls}>
          <KeyRound size={16} />
          {submitting ? 'Resetting…' : 'Reset password'}
        </button>
      </form>
    </AuthShell>
  );
}
