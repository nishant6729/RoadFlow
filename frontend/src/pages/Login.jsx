import { useState } from 'react';
import { Link, useNavigate, useLocation } from 'react-router-dom';
import toast from 'react-hot-toast';
import { Route, LogIn, ArrowLeft, MailCheck, AlertTriangle, ChevronRight } from 'lucide-react';
import { useAuth, ROLE_LABELS } from '../context/AuthContext';
import { ROLE_CARDS } from '../utils/roles';
import { authApi, showError } from '../services/api';

const inputCls =
  'w-full rounded-md border border-slate-300 bg-white px-3.5 py-2.5 text-sm text-navy outline-none placeholder:text-slate-400 focus:border-teal-600 focus:ring-2 focus:ring-teal-600/15';

export default function Login() {
  const [selectedRole, setSelectedRole] = useState(null); // ROLE_CARDS value, or null = pick a role
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState(null);
  const [pendingEmail, setPendingEmail] = useState(null);
  const [resending, setResending] = useState(false);
  const [resent, setResent] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const from = location.state?.from?.pathname || '/dashboard';

  const roleCard = ROLE_CARDS.find((r) => r.value === selectedRole) || null;

  const pickRole = (value) => {
    setSelectedRole(value);
    setError(null);
    setPendingEmail(null);
    setResent(false);
  };

  const backToRoles = () => {
    setSelectedRole(null);
    setError(null);
    setPendingEmail(null);
    setResent(false);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!email.trim() || !password) {
      setError('Enter your email and password');
      return;
    }
    setSubmitting(true);
    setError(null);
    setPendingEmail(null);
    setResent(false);
    try {
      await login(email.trim(), password, selectedRole);
      toast.success('Welcome back to RoadFlow');
      navigate(from, { replace: true });
    } catch (err) {
      // Show the backend's message verbatim (role mismatch / pending account).
      const msg = err?.backendMessage || err?.message || 'Login failed — check your credentials';
      setError(msg);
      if (/verif|pending|approv/i.test(msg)) setPendingEmail(email.trim());
      showError(err, 'Login failed — check your credentials');
    } finally {
      setSubmitting(false);
    }
  };

  const resendVerification = async () => {
    if (!pendingEmail) return;
    setResending(true);
    try {
      const data = await authApi.resendVerification(pendingEmail);
      setResent(true);
      toast.success(data?.message || 'Verification email sent — check your inbox');
    } catch (err) {
      showError(err, 'Could not resend the verification email');
    } finally {
      setResending(false);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-[#F7F9FC]">
      <header className="flex items-center justify-center gap-2.5 pt-12">
        <span className="flex h-10 w-10 items-center justify-center rounded-lg bg-teal-600 text-white">
          <Route size={22} />
        </span>
        <p className="text-xl font-bold tracking-tight text-navy">RoadFlow</p>
      </header>

      <main className="flex flex-1 justify-center px-4 pb-16 pt-12 sm:pt-16">
        <div className="w-full max-w-[560px]">
          {!roleCard ? (
            <>
              <h1 className="text-center text-[1.75rem] font-bold leading-tight tracking-tight text-navy">
                Welcome to RoadFlow
              </h1>
              <p className="mt-2 text-center text-[15px] text-slate-500">
                Select your workspace to continue.
              </p>

              <div className="mt-9 grid gap-3 sm:grid-cols-2">
                {ROLE_CARDS.map(({ value, label, icon: Icon, description }) => (
                  <button
                    key={value}
                    type="button"
                    onClick={() => pickRole(value)}
                    className="flex items-center gap-3.5 rounded-lg border border-slate-200 bg-white px-4 py-4 text-left transition hover:border-teal-600/50 hover:shadow-sm focus:outline-none focus-visible:ring-2 focus-visible:ring-teal-600/40"
                  >
                    <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-md bg-navy text-teal-300">
                      <Icon size={19} />
                    </span>
                    <span className="min-w-0 flex-1">
                      <span className="block text-sm font-semibold text-navy">{label}</span>
                      <span className="block truncate text-[13px] text-slate-500">{description}</span>
                    </span>
                    <ChevronRight size={16} className="shrink-0 text-slate-400" />
                  </button>
                ))}
              </div>

              <p className="mt-7 text-center text-sm text-slate-500">
                Don&apos;t have an account?{' '}
                <Link to="/register" className="font-semibold text-teal-700 hover:underline">
                  Create one
                </Link>
              </p>
            </>
          ) : (
            <div className="mx-auto w-full max-w-md">
              <button
                type="button"
                onClick={backToRoles}
                className="mb-6 inline-flex items-center gap-1.5 text-sm font-semibold text-slate-500 hover:text-navy"
              >
                <ArrowLeft size={16} /> All roles
              </button>
              <div className="mb-6 flex items-center gap-3">
                <span className="flex h-11 w-11 items-center justify-center rounded-md bg-navy text-teal-300">
                  <roleCard.icon size={22} />
                </span>
                <div>
                  <h2 className="text-[1.65rem] font-bold leading-tight tracking-tight text-navy">
                    Sign in as {ROLE_LABELS[selectedRole] || roleCard.label}
                  </h2>
                  <p className="text-sm text-slate-500">{roleCard.description}</p>
                </div>
              </div>

              {error && (
                <div className="mb-4 flex items-start gap-2.5 rounded-md border border-red-200 bg-red-50 px-3.5 py-3 text-sm text-red-800" role="alert">
                  <AlertTriangle size={18} className="mt-0.5 shrink-0 text-red-500" />
                  <div className="min-w-0">
                    <p className="font-semibold">Couldn&apos;t sign you in</p>
                    <p className="mt-0.5 break-words">{error}</p>
                    {pendingEmail && (
                      <button
                        type="button"
                        onClick={resendVerification}
                        disabled={resending || resent}
                        className="mt-2 inline-flex items-center gap-1.5 rounded-md bg-red-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-red-700 disabled:opacity-60"
                      >
                        <MailCheck size={14} />
                        {resent ? 'Verification email sent' : resending ? 'Sending…' : 'Resend verification email'}
                      </button>
                    )}
                  </div>
                </div>
              )}

              <form onSubmit={handleSubmit} className="space-y-4">
                <div>
                  <label htmlFor="email" className="mb-1.5 block text-sm font-semibold text-slate-700">
                    Email address
                  </label>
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
                <div>
                  <label htmlFor="password" className="mb-1.5 block text-sm font-semibold text-slate-700">
                    Password
                  </label>
                  <input
                    id="password"
                    type="password"
                    autoComplete="current-password"
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    placeholder="••••••••••"
                    className={inputCls}
                  />
                </div>
                <button
                  type="submit"
                  disabled={submitting}
                  className="flex w-full items-center justify-center gap-2 rounded-md bg-teal-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-teal-700 disabled:opacity-60"
                >
                  <LogIn size={16} />
                  {submitting ? 'Signing in…' : `Sign in as ${ROLE_LABELS[selectedRole] || roleCard.label}`}
                </button>
              </form>

              <div className="mt-5 flex items-center justify-between text-sm">
                <Link to="/forgot-password" className="font-semibold text-teal-700 hover:underline">
                  Forgot password?
                </Link>
                <Link to="/register" className="font-semibold text-teal-700 hover:underline">
                  Create account
                </Link>
              </div>
            </div>
          )}
        </div>
      </main>
    </div>
  );
}
