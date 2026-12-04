import { Loader2, Inbox, AlertTriangle } from 'lucide-react';
import { ROLE_LABELS } from '../context/AuthContext';

export const STATUS_META = {
  DRAFT: { label: 'Draft', classes: 'bg-slate-100 text-slate-700 ring-slate-300' },
  SUBMITTED: { label: 'Submitted', classes: 'bg-sky-100 text-sky-800 ring-sky-300' },
  SCHEDULED: { label: 'Scheduled', classes: 'bg-indigo-100 text-indigo-800 ring-indigo-300' },
  INSPECTED: { label: 'Inspected', classes: 'bg-amber-100 text-amber-800 ring-amber-300' },
  APPROVED: { label: 'Approved', classes: 'bg-emerald-100 text-emerald-800 ring-emerald-300' },
  REJECTED: { label: 'Rejected', classes: 'bg-red-100 text-red-800 ring-red-300' },
  PARTLY_APPROVED: { label: 'Partly Approved', classes: 'bg-orange-100 text-orange-800 ring-orange-300' },
  ACTIVE: { label: 'Active', classes: 'bg-emerald-100 text-emerald-800 ring-emerald-300' },
  INACTIVE: { label: 'Inactive', classes: 'bg-slate-100 text-slate-700 ring-slate-300' },
  OPEN: { label: 'Open', classes: 'bg-slate-100 text-slate-700 ring-slate-300' },
};

export function StatusBadge({ status, className = '' }) {
  const meta = STATUS_META[String(status || '').toUpperCase()] || {
    label: status || '—',
    classes: 'bg-slate-100 text-slate-700 ring-slate-300',
  };
  return (
    <span
      className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-semibold ring-1 ring-inset ${meta.classes} ${className}`}
    >
      {meta.label}
    </span>
  );
}

export function RoleBadge({ role }) {
  return (
    <span className="inline-flex items-center rounded-full bg-teal-50 px-2.5 py-0.5 text-xs font-semibold text-teal-700 ring-1 ring-inset ring-teal-200">
      {ROLE_LABELS[role] || role || '—'}
    </span>
  );
}

export function Spinner({ label = 'Loading…' }) {
  return (
    <div className="flex items-center justify-center gap-2 py-12 text-slateblue">
      <Loader2 className="h-5 w-5 animate-spin" />
      <span className="text-sm font-medium">{label}</span>
    </div>
  );
}

export function EmptyState({ title = 'Nothing here yet', subtitle, action }) {
  return (
    <div className="flex flex-col items-center justify-center rounded-xl border border-dashed border-slate-300 bg-white px-6 py-12 text-center">
      <Inbox className="mb-3 h-10 w-10 text-slate-300" />
      <p className="text-sm font-semibold text-navy">{title}</p>
      {subtitle && <p className="mt-1 max-w-sm text-sm text-slate-500">{subtitle}</p>}
      {action && <div className="mt-4">{action}</div>}
    </div>
  );
}

export function ErrorState({ message, onRetry }) {
  return (
    <div className="flex flex-col items-center justify-center rounded-xl border border-red-200 bg-red-50 px-6 py-10 text-center">
      <AlertTriangle className="mb-3 h-8 w-8 text-red-500" />
      <p className="text-sm font-semibold text-red-800">Couldn&apos;t load this data</p>
      <p className="mt-1 max-w-md text-sm text-red-600">{message || 'The server returned an error.'}</p>
      {onRetry && (
        <button
          onClick={onRetry}
          className="mt-4 rounded-lg bg-red-600 px-4 py-2 text-sm font-semibold text-white hover:bg-red-700"
        >
          Try again
        </button>
      )}
    </div>
  );
}

export function StatCard({ icon: Icon, label, value, sub, accent = 'bg-teal-500' }) {
  return (
    <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
      <div className="flex items-center justify-between">
        <p className="text-sm font-medium text-slate-500">{label}</p>
        <span className={`flex h-9 w-9 items-center justify-center rounded-lg ${accent} text-white`}>
          <Icon size={18} />
        </span>
      </div>
      <p className="mt-2 text-3xl font-bold tracking-tight text-navy">{value ?? '—'}</p>
      {sub && <p className="mt-1 text-xs text-slate-500">{sub}</p>}
    </div>
  );
}

export function ProgressBar({ value, className = '' }) {
  const pct = Math.max(0, Math.min(100, Number(value) || 0));
  return (
    <div className={`h-2 w-full overflow-hidden rounded-full bg-slate-200 ${className}`}>
      <div
        className="h-full rounded-full bg-teal-500 transition-all"
        style={{ width: `${pct}%` }}
      />
    </div>
  );
}

export function Modal({ open, onClose, title, children, wide = false }) {
  if (!open) return null;
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
      <div className="absolute inset-0 bg-navy/60 backdrop-blur-[1px]" onClick={onClose} />
      <div
        className={`relative w-full ${wide ? 'max-w-3xl' : 'max-w-lg'} max-h-[90vh] overflow-y-auto rounded-2xl bg-white p-6 shadow-pop`}
      >
        <div className="mb-4 flex items-start justify-between">
          <h2 className="text-lg font-bold text-navy">{title}</h2>
          <button
            onClick={onClose}
            className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-700"
            aria-label="Close"
          >
            ✕
          </button>
        </div>
        {children}
      </div>
    </div>
  );
}

export function ConfirmDialog({ open, onClose, onConfirm, title, message, confirmLabel = 'Confirm', danger = false, loading = false, children }) {
  return (
    <Modal open={open} onClose={onClose} title={title}>
      <p className="text-sm leading-relaxed text-slate-600">{message}</p>
      {children}
      <div className="mt-6 flex justify-end gap-3">
        <button
          onClick={onClose}
          className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
        >
          Cancel
        </button>
        <button
          onClick={onConfirm}
          disabled={loading}
          className={`rounded-lg px-4 py-2 text-sm font-semibold text-white disabled:opacity-60 ${
            danger ? 'bg-red-600 hover:bg-red-700' : 'bg-teal-600 hover:bg-teal-700'
          }`}
        >
          {loading ? 'Please wait…' : confirmLabel}
        </button>
      </div>
    </Modal>
  );
}
