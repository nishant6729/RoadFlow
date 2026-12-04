import { Link } from 'react-router-dom';
import { ShieldAlert, Compass } from 'lucide-react';

export function AccessDenied() {
  return (
    <div className="flex min-h-[60vh] flex-col items-center justify-center text-center">
      <span className="flex h-16 w-16 items-center justify-center rounded-2xl bg-red-100 text-red-600">
        <ShieldAlert size={32} />
      </span>
      <h1 className="mt-5 text-2xl font-extrabold tracking-tight text-navy">Access denied</h1>
      <p className="mt-2 max-w-sm text-sm leading-relaxed text-slate-500">
        Your role doesn&apos;t have permission to view this page. If you think this is a mistake,
        ask an admin to check your role.
      </p>
      <Link to="/dashboard" className="mt-6 rounded-lg bg-teal-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-teal-700">
        Back to dashboard
      </Link>
    </div>
  );
}

export function NotFound() {
  return (
    <div className="flex min-h-[60vh] flex-col items-center justify-center text-center">
      <span className="flex h-16 w-16 items-center justify-center rounded-2xl bg-slate-100 text-slateblue">
        <Compass size={32} />
      </span>
      <h1 className="mt-5 text-2xl font-extrabold tracking-tight text-navy">Page not found</h1>
      <p className="mt-2 max-w-sm text-sm leading-relaxed text-slate-500">
        The page you&apos;re looking for doesn&apos;t exist or was moved.
      </p>
      <Link to="/dashboard" className="mt-6 rounded-lg bg-teal-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-teal-700">
        Back to dashboard
      </Link>
    </div>
  );
}
