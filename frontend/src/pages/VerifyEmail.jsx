import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import toast from 'react-hot-toast';
import { MailCheck, AlertTriangle, CheckCircle2, Loader2 } from 'lucide-react';
import { authApi, showError } from '../services/api';
import AuthShell from '../components/AuthShell';

export default function VerifyEmail() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token') || '';
  const [state, setState] = useState(token ? 'loading' : 'missing'); // loading | success | error | missing
  const [message, setMessage] = useState(null);
  const [resending, setResending] = useState(false);
  const [resent, setResent] = useState(false);
  const [email, setEmail] = useState('');

  useEffect(() => {
    if (!token) return;
    let cancelled = false;
    authApi
      .verify(token)
      .then((data) => {
        if (cancelled) return;
        setMessage(data?.message || null);
        setState('success');
        toast.success('Email verified');
      })
      .catch((err) => {
        if (cancelled) return;
        setMessage(err?.backendMessage || err?.message || 'Verification failed');
        setState('error');
      });
    return () => {
      cancelled = true;
    };
  }, [token]);

  const resendVerification = async (e) => {
    e.preventDefault();
    if (!email.trim()) return;
    setResending(true);
    try {
      const data = await authApi.resendVerification(email.trim());
      setResent(true);
      toast.success(data?.message || 'Verification email sent — check your inbox');
    } catch (err) {
      showError(err, 'Could not resend the verification email');
    } finally {
      setResending(false);
    }
  };

  if (state === 'loading') {
    return (
      <AuthShell title="Verifying your email…" subtitle="Please wait while we confirm your email address.">
        <div className="flex items-center justify-center gap-2 py-8 text-slateblue">
          <Loader2 className="h-5 w-5 animate-spin" />
          <span className="text-sm font-medium">Verifying…</span>
        </div>
      </AuthShell>
    );
  }

  if (state === 'success') {
    return (
      <AuthShell
        title="Email verified"
        subtitle="Your email address is confirmed."
        footer={
          <Link to="/login" className="font-semibold text-teal-700 hover:underline">
            Sign in to RoadFlow →
          </Link>
        }
      >
        <div className="flex items-start gap-3 rounded-xl border border-teal-200 bg-teal-50 px-4 py-4">
          <CheckCircle2 size={20} className="mt-0.5 shrink-0 text-teal-600" />
          <div className="text-sm text-teal-900">
            {message && <p className="font-semibold">{message}</p>}
            <p className={!message ? '' : 'mt-1'}>
              Your email is verified. If your account also needs admin approval, an administrator
              will approve it — you can sign in once that is done.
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

  // error | missing
  return (
    <AuthShell
      title={state === 'missing' ? 'Verification link missing' : 'Verification failed'}
      subtitle={
        state === 'missing'
          ? 'This page needs a verification token from the link in your email.'
          : 'We could not verify your email with this link.'
      }
      footer={
        <Link to="/login" className="font-semibold text-teal-700 hover:underline">
          Back to sign in
        </Link>
      }
    >
      <div className="flex items-start gap-3 rounded-xl border border-red-200 bg-red-50 px-4 py-4">
        <AlertTriangle size={20} className="mt-0.5 shrink-0 text-red-500" />
        <p className="text-sm text-red-800">
          {state === 'missing'
            ? 'No verification token was found in the URL. Open the verification link from your email again.'
            : message || 'The verification link may have expired or already been used.'}
        </p>
      </div>
      <form onSubmit={resendVerification} className="mt-5 space-y-3">
        <p className="text-sm text-slate-600">Request a fresh verification email:</p>
        <div className="flex gap-2">
          <input
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="you@roadflow.in"
            autoComplete="email"
            className="min-w-0 flex-1 rounded-lg border border-slate-300 bg-white px-3.5 py-2.5 text-sm text-navy outline-none focus:border-teal-500 focus:ring-2 focus:ring-teal-500/30"
          />
          <button
            type="submit"
            disabled={resending || resent || !email.trim()}
            className="inline-flex shrink-0 items-center gap-2 rounded-lg bg-teal-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-teal-700 disabled:opacity-60"
          >
            <MailCheck size={16} />
            {resent ? 'Email sent' : resending ? 'Sending…' : 'Resend'}
          </button>
        </div>
      </form>
    </AuthShell>
  );
}
