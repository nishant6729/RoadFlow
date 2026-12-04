import { Link } from 'react-router-dom';
import { Route } from 'lucide-react';

/**
 * Minimal public-page shell for the auth screens (register, forgot/reset
 * password, email verification). Keeps the navy/teal brand consistent with
 * the login page without duplicating its two-panel layout.
 */
export default function AuthShell({ title, subtitle, children, footer }) {
  return (
    <div className="flex min-h-screen items-center justify-center bg-ink px-5 py-10">
      <div className="w-full max-w-md">
        <div className="mb-7 flex items-center justify-center gap-3">
          <span className="flex h-10 w-10 items-center justify-center rounded-md bg-teal-500 text-white">
            <Route size={22} />
          </span>
          <div>
            <p className="text-lg font-bold leading-tight text-navy">RoadFlow</p>
            <p className="text-[11px] font-medium uppercase tracking-[0.14em] text-slate-400">
              RFI Workflow &amp; Layer-wise Progress
            </p>
          </div>
        </div>
        <div className="rounded-md border border-slate-200 bg-white p-6 shadow-card sm:p-7">
          <h1 className="text-[1.5rem] font-bold leading-tight tracking-tight text-navy">{title}</h1>
          {subtitle && <p className="mt-1.5 text-sm leading-relaxed text-slate-500">{subtitle}</p>}
          <div className="mt-6">{children}</div>
        </div>
        {footer !== undefined ? (
          <div className="mt-5 text-center text-sm text-slate-500">{footer}</div>
        ) : (
          <p className="mt-5 text-center text-sm text-slate-500">
            <Link to="/login" className="font-semibold text-teal-700 hover:underline">
              ← Back to sign in
            </Link>
          </p>
        )}
      </div>
    </div>
  );
}

export const inputCls =
  'w-full rounded-md border border-slate-300 bg-white px-3.5 py-2.5 text-sm text-navy outline-none placeholder:text-slate-400 focus:border-teal-600 focus:ring-2 focus:ring-teal-600/15';

export const labelCls = 'mb-1.5 block text-sm font-semibold text-slate-700';

export const primaryBtnCls =
  'flex w-full items-center justify-center gap-2 rounded-md bg-teal-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-teal-700 disabled:opacity-60';
