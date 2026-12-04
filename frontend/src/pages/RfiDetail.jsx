import { useEffect, useState } from 'react';
import { useNavigate, useParams, Link } from 'react-router-dom';
import toast from 'react-hot-toast';
import {
  ArrowLeft, CheckCircle2, XCircle, Clock, Send, CalendarClock, ClipboardCheck,
  RotateCcw, Split, History, FileText, AlertTriangle,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { rfiApi, progressApi, showError } from '../services/api';
import {
  StatusBadge, Spinner, ErrorState, ConfirmDialog, Modal,
} from '../components/ui';
import { formatChainage, parseChainage } from '../utils/chainage';
import { rfiLayer, rfiPackage, dtoStartM, dtoEndM, dtoChainageRange, dtoLengthKm } from '../utils/dto';

const FLOW = ['DRAFT', 'SUBMITTED', 'SCHEDULED', 'INSPECTED', 'APPROVED'];
const TERMINAL = ['REJECTED', 'PARTLY_APPROVED'];

function Timeline({ status }) {
  const current = String(status || 'DRAFT').toUpperCase();
  const isTerminal = TERMINAL.includes(current);
  const activeIdx = FLOW.indexOf(current);
  const steps = FLOW.map((s, i) => ({
    name: s,
    done: isTerminal ? true : i < activeIdx,
    current: i === activeIdx && !isTerminal,
  }));
  return (
    <ol className="space-y-0">
      {steps.map((s, i) => (
        <li key={s.name} className="relative flex gap-3 pb-5 last:pb-0">
          {i < steps.length - 1 && (
            <span className={`absolute left-[11px] top-6 h-full w-0.5 ${s.done || s.current ? 'bg-teal-500' : 'bg-slate-200'}`} />
          )}
          <span
            className={`relative z-10 flex h-6 w-6 shrink-0 items-center justify-center rounded-full ${
              s.done ? 'bg-teal-500 text-white' : s.current ? 'bg-teal-100 text-teal-700 ring-2 ring-teal-500' : 'bg-slate-200 text-slate-500'
            }`}
          >
            {s.done ? <CheckCircle2 size={14} /> : <span className="h-2 w-2 rounded-full bg-current" />}
          </span>
          <div className="pt-0.5">
            <p className={`text-sm font-semibold ${s.done || s.current ? 'text-navy' : 'text-slate-400'}`}>
              {s.name.replace(/_/g, ' ')}
            </p>
          </div>
        </li>
      ))}
      {isTerminal && (
        <li className="relative flex gap-3">
          <span className={`relative z-10 flex h-6 w-6 items-center justify-center rounded-full ${current === 'REJECTED' ? 'bg-red-500 text-white' : 'bg-orange-500 text-white'}`}>
            {current === 'REJECTED' ? <XCircle size={14} /> : <Split size={14} />}
          </span>
          <p className="pt-0.5 text-sm font-semibold text-navy">{current.replace(/_/g, ' ')}</p>
        </li>
      )}
    </ol>
  );
}

export default function RfiDetail() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { role, user } = useAuth();
  const [rfi, setRfi] = useState(null);
  const [audit, setAudit] = useState([]);
  const [segments, setSegments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(null);
  const [confirm, setConfirm] = useState(null); // {action, title, message, confirmLabel, danger}
  const [remarks, setRemarks] = useState('');
  const [inspectionResult, setInspectionResult] = useState('PASS');
  const [partialOpen, setPartialOpen] = useState(false);
  const [partialStart, setPartialStart] = useState('');
  const [partialEnd, setPartialEnd] = useState('');

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const [data, auditData] = await Promise.all([
        rfiApi.get(id),
        rfiApi.audit(id).catch(() => []),
      ]);
      setRfi(data);
      setAudit(auditData);
      // Approved segments for this RFI's layer+range come from package progress.
      if (data?.packageId) {
        progressApi
          .package(data.packageId)
          .then((prog) => {
            const layer = (prog?.layers || []).find((l) => l.layerId === data.layerId);
            const all = layer?.approvedSegments || [];
            const sM = dtoStartM(data);
            const eM = dtoEndM(data);
            setSegments(
              all.filter((seg) => {
                const ss = dtoStartM(seg);
                const se = dtoEndM(seg);
                if (ss == null || se == null || sM == null || eM == null) return true;
                return se > sM && ss < eM;
              }),
            );
          })
          .catch(() => {});
      }
    } catch (err) {
      setError(err.backendMessage || err.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id]);

  if (loading) return <Spinner label="Loading RFI…" />;
  if (error) return <ErrorState message={error} onRetry={load} />;
  if (!rfi) return <ErrorState message="RFI not found." onRetry={() => navigate('/rfis')} />;

  const status = String(rfi.status || 'DRAFT').toUpperCase();
  const isOwner = rfi.createdByEmail && user?.email && rfi.createdByEmail === user.email;
  const canSubmit = (role === 'CONTRACTOR' || role === 'ADMIN') && status === 'DRAFT';
  const canSchedule = role === 'ENGINEER' && status === 'SUBMITTED';
  const canInspect = role === 'ENGINEER' && status === 'SCHEDULED';
  const canDecide = role === 'ENGINEER' && status === 'INSPECTED';
  const canResubmit = (role === 'CONTRACTOR' || role === 'ADMIN') && (status === 'REJECTED' || status === 'PARTLY_APPROVED');
  const canEdit = (role === 'CONTRACTOR' || role === 'ADMIN') && status === 'DRAFT';

  const startM = dtoStartM(rfi);
  const endM = dtoEndM(rfi);
  const rangeText = dtoChainageRange(rfi);
  const length = dtoLengthKm(rfi);

  const runAction = async (action, payload = {}) => {
    setBusy(action);
    try {
      let updated;
      switch (action) {
        case 'submit': updated = await rfiApi.submit(id); break;
        case 'schedule': updated = await rfiApi.schedule(id, payload); break;
        case 'inspect': updated = await rfiApi.inspect(id, payload); break;
        case 'approve': updated = await rfiApi.approve(id, payload); break;
        case 'reject': updated = await rfiApi.reject(id, payload); break;
        case 'partial-approve': updated = await rfiApi.partialApprove(id, payload); break;
        case 'resubmit': updated = await rfiApi.resubmit(id, payload); break;
        default: throw new Error('Unknown action');
      }
      toast.success(`RFI ${action.replace('-', ' ')}d successfully`);
      setConfirm(null);
      setRemarks('');
      if (updated) setRfi(updated);
      const freshAudit = await rfiApi.audit(id).catch(() => []);
      setAudit(freshAudit);
    } catch (err) {
      showError(err, `Could not ${action} RFI`);
    } finally {
      setBusy(null);
    }
  };

  const ask = (action, title, message, confirmLabel, danger = false) => {
    setRemarks('');
    setInspectionResult('PASS');
    setConfirm({ action, title, message, confirmLabel, danger });
  };

  // Partial approval preview (bounds are the RFI's own range)
  const ps = parseChainage(partialStart);
  const pe = parseChainage(partialEnd);
  const partialValid =
    !ps.error && !pe.error && pe.value > ps.value &&
    startM != null && endM != null && ps.value >= startM && pe.value <= endM;
  const rejectedBefore = !ps.error && startM != null && ps.value > startM
    ? ((ps.value - startM) / 1000).toFixed(2) : '0.00';
  const rejectedAfter = !pe.error && endM != null && pe.value < endM
    ? ((endM - pe.value) / 1000).toFixed(2) : '0.00';

  const actionBtn = (label, Icon, onClick, disabled, disabledReason, primary = false) => (
    <span className="inline-block" title={disabled ? disabledReason : ''}>
      <button
        onClick={onClick}
        disabled={disabled || !!busy}
        className={`inline-flex items-center gap-2 rounded-lg px-4 py-2.5 text-sm font-semibold disabled:cursor-not-allowed disabled:opacity-40 ${
          primary
            ? 'bg-teal-600 text-white hover:bg-teal-700'
            : 'border border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
        }`}
      >
        <Icon size={16} /> {label}
      </button>
    </span>
  );

  const keyDates = [
    ['Raised', rfi.createdAt],
    ['Submitted', rfi.submittedAt],
    ['Scheduled', rfi.scheduledAt],
    ['Inspected', rfi.inspectedAt],
    ['Decided', rfi.decidedAt],
  ];

  return (
    <div className="space-y-5">
      <div>
        <button onClick={() => navigate('/rfis')} className="mb-3 inline-flex items-center gap-1.5 text-sm font-semibold text-slate-500 hover:text-navy">
          <ArrowLeft size={15} /> Back to RFIs
        </button>
        <div className="flex flex-wrap items-center gap-3">
          <h1 className="text-2xl font-extrabold tracking-tight text-navy">
            {rfi.rfiNumber || `RFI-${rfi.id}`}
          </h1>
          <StatusBadge status={status} />
          {rfi.revision != null && (
            <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-600 ring-1 ring-inset ring-slate-300">
              Revision R{rfi.revision}
            </span>
          )}
        </div>
        <p className="mt-1 text-sm text-slate-500">
          {rfiPackage(rfi)} · {rfiLayer(rfi)} · {rangeText}
          {length && ` · ${length} km`}
        </p>
      </div>

      <div className="grid gap-5 lg:grid-cols-3">
        {/* Main column */}
        <div className="space-y-5 lg:col-span-2">
          <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
            <h2 className="mb-3 text-base font-bold text-navy">Work description</h2>
            <p className="text-sm leading-relaxed text-slate-600">{rfi.description || 'No description provided.'}</p>
            <dl className="mt-5 grid grid-cols-2 gap-4 text-sm sm:grid-cols-3">
              <div>
                <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Raised by</dt>
                <dd className="mt-0.5 font-medium text-navy">{rfi.createdByName || '—'}</dd>
              </div>
              <div>
                <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Raised on</dt>
                <dd className="mt-0.5 font-medium text-navy">{(rfi.createdAt || '').slice(0, 10) || '—'}</dd>
              </div>
              <div>
                <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Assigned engineer</dt>
                <dd className="mt-0.5 font-medium text-navy">{rfi.assignedEngineerName || '—'}</dd>
              </div>
            </dl>
            {rfi.remarks && (
              <div className={`mt-4 flex items-start gap-2 rounded-lg border px-3.5 py-3 text-sm ${
                status === 'REJECTED' ? 'border-red-200 bg-red-50 text-red-700' : 'border-slate-200 bg-slate-50 text-slate-700'
              }`}>
                {status === 'REJECTED' ? <AlertTriangle size={16} className="mt-0.5 shrink-0" /> : <FileText size={16} className="mt-0.5 shrink-0" />}
                <span><strong>Remarks:</strong> {rfi.remarks}</span>
              </div>
            )}
          </div>

          {/* Key dates */}
          <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
            <h2 className="mb-3 flex items-center gap-2 text-base font-bold text-navy">
              <Clock size={18} className="text-teal-600" /> Key dates
            </h2>
            <dl className="grid grid-cols-2 gap-4 text-sm sm:grid-cols-3">
              {keyDates.map(([label, value]) => (
                <div key={label}>
                  <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">{label}</dt>
                  <dd className="mt-0.5 font-medium text-navy">
                    {value ? String(value).replace('T', ' ').slice(0, 16) : '—'}
                  </dd>
                </div>
              ))}
            </dl>
          </div>

          {/* Approved segments overlapping this RFI */}
          {segments.length > 0 && (
            <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
              <h2 className="mb-3 text-base font-bold text-navy">Approved segments on this stretch</h2>
              <div className="space-y-2">
                {segments.map((s, i) => (
                  <div key={s.id || i} className="flex flex-wrap items-center gap-3 rounded-lg border border-slate-100 px-4 py-2.5 text-sm">
                    <span className="font-mono text-xs font-semibold text-navy">
                      {dtoChainageRange(s)}
                    </span>
                    <span className="text-slate-500">
                      {dtoLengthKm(s)} km
                    </span>
                    <span className="ml-auto"><StatusBadge status={s.status || 'APPROVED'} /></span>
                  </div>
                ))}
              </div>
            </div>
          )}

          {/* Audit history */}
          <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
            <h2 className="mb-3 flex items-center gap-2 text-base font-bold text-navy">
              <History size={18} className="text-teal-600" /> Audit history
            </h2>
            {audit.length === 0 ? (
              <p className="text-sm text-slate-500">No audit events recorded yet.</p>
            ) : (
              <ul className="space-y-3">
                {audit.map((a, i) => (
                  <li key={a.id || i} className="flex gap-3 text-sm">
                    <span className="mt-1.5 h-2 w-2 shrink-0 rounded-full bg-slateblue" />
                    <div>
                      <p className="font-medium text-navy">
                        {a.action || a.event || a.type}
                        {(a.oldValue || a.newValue) && (
                          <span className="font-normal text-slate-500">
                            {' '}{a.oldValue ? `${a.oldValue} → ` : ''}{a.newValue || ''}
                          </span>
                        )}
                      </p>
                      <p className="text-xs text-slate-500">
                        {(a.timestamp || a.createdAt || '').replace('T', ' ').slice(0, 19) || ''}
                        {a.userId ? ` · user #${a.userId}` : ''}
                      </p>
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </div>

        {/* Side column */}
        <div className="space-y-5">
          <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
            <h2 className="mb-4 text-base font-bold text-navy">Status timeline</h2>
            <Timeline status={status} />
          </div>

          <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
            <h2 className="mb-4 text-base font-bold text-navy">Actions</h2>
            <div className="flex flex-col gap-2.5">
              {actionBtn('Submit RFI', Send, () => ask('submit', 'Submit RFI', 'Submit this RFI for inspection scheduling? The engineer will be notified.', 'Submit'), !canSubmit, canSubmit ? '' : status === 'DRAFT' ? 'Only the contractor (or admin) can submit a draft.' : 'Only drafts can be submitted.', true)}
              {actionBtn('Schedule inspection', CalendarClock, () => ask('schedule', 'Schedule inspection', 'Schedule the site inspection for this RFI? It moves to SCHEDULED.', 'Schedule'), !canSchedule, canSchedule ? '' : 'Only an engineer can schedule a SUBMITTED RFI.')}
              {actionBtn('Mark inspected', ClipboardCheck, () => ask('inspect', 'Mark as inspected', 'Record the inspection outcome for this stretch.', 'Mark inspected'), !canInspect, canInspect ? '' : 'Only an engineer can mark a SCHEDULED RFI as inspected.')}
              {actionBtn('Approve', CheckCircle2, () => ask('approve', 'Approve RFI', `Approve the full stretch ${rangeText} (${length} km) for ${rfiLayer(rfi)}?`, 'Approve'), !canDecide, canDecide ? '' : 'Only an engineer can approve an INSPECTED RFI.', true)}
              {actionBtn('Partial approve', Split, () => {
                setPartialStart(rfi.startChainage || formatChainage(startM));
                setPartialEnd(rfi.endChainage || formatChainage(endM));
                setRemarks('');
                setPartialOpen(true);
              }, !canDecide, canDecide ? '' : 'Only an engineer can partially approve an INSPECTED RFI.')}
              {actionBtn('Reject', XCircle, () => ask('reject', 'Reject RFI', 'Reject this RFI? A reason is required — the contractor will need it to resubmit.', 'Reject', true), !canDecide, canDecide ? '' : 'Only an engineer can reject an INSPECTED RFI.')}
              {actionBtn('Resubmit', RotateCcw, () => ask('resubmit', 'Resubmit RFI', 'Resubmit this RFI for a fresh inspection cycle? It will go back to SUBMITTED.', 'Resubmit'), !canResubmit, canResubmit ? '' : 'Only rejected or partly-approved RFIs can be resubmitted.', true)}
              {canEdit && (
                <Link to={`/rfis/${id}/edit`} className="inline-flex items-center justify-center gap-2 rounded-lg border border-slate-300 px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50">
                  <FileText size={16} /> Edit draft
                </Link>
              )}
              {!canSubmit && !canSchedule && !canInspect && !canDecide && !canResubmit && (
                <p className="text-xs leading-relaxed text-slate-400">
                  No actions are available for your role at the current status ({status.replace(/_/g, ' ')}).
                  {isOwner ? '' : ' You are not the owner of this RFI.'}
                </p>
              )}
            </div>
          </div>
        </div>
      </div>

      {/* Generic confirm dialog (with optional remarks / inspection result) */}
      <ConfirmDialog
        open={!!confirm}
        onClose={() => setConfirm(null)}
        onConfirm={() => {
          const payload = {};
          if (confirm?.action === 'reject' && !remarks.trim()) {
            toast.error('A rejection reason is required');
            return;
          }
          if (confirm?.action === 'inspect') {
            payload.inspectionResult = inspectionResult;
          }
          if (remarks.trim()) payload.remarks = remarks.trim();
          runAction(confirm.action, payload);
        }}
        title={confirm?.title || ''}
        message={confirm?.message || ''}
        confirmLabel={confirm?.confirmLabel || 'Confirm'}
        danger={confirm?.danger}
        loading={!!busy}
      >
        {confirm?.action === 'inspect' && (
          <div className="mt-4">
            <label className="mb-1 block text-sm font-semibold text-slate-700">Inspection result *</label>
            <select
              value={inspectionResult}
              onChange={(e) => setInspectionResult(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 text-sm outline-none focus:border-teal-500"
            >
              <option value="PASS">PASS — work meets spec</option>
              <option value="PARTIAL">PARTIAL — partly meets spec (partial approval possible)</option>
              <option value="FAIL">FAIL — defects found</option>
            </select>
          </div>
        )}
        {(confirm?.action === 'reject' || confirm?.action === 'approve' || confirm?.action === 'inspect' || confirm?.action === 'schedule' || confirm?.action === 'resubmit') && (
          <div className="mt-4">
            <label className="mb-1 block text-sm font-semibold text-slate-700">
              Remarks {confirm?.action === 'reject' ? '*' : '(optional)'}
            </label>
            <textarea
              value={remarks}
              onChange={(e) => setRemarks(e.target.value)}
              rows={3}
              placeholder={confirm?.action === 'reject' ? 'e.g. Compaction not as per spec on 10+500 to 10+620' : 'Add a note for the record…'}
              className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 text-sm outline-none focus:border-teal-500 focus:ring-2 focus:ring-teal-500/30"
            />
          </div>
        )}
      </ConfirmDialog>

      {/* Partial approval modal */}
      <Modal open={partialOpen} onClose={() => setPartialOpen(false)} title="Partial approval" wide>
        <p className="text-sm text-slate-600">
          Approve only part of <span className="font-mono font-semibold text-navy">{rangeText}</span>.
          The approved sub-range becomes APPROVED; the rest is rejected and the contractor resubmits it as a new revision.
        </p>
        <div className="mt-5 grid gap-4 sm:grid-cols-2">
          <div>
            <label className="mb-1 block text-sm font-semibold text-slate-700">Approved from *</label>
            <input
              value={partialStart}
              onChange={(e) => setPartialStart(e.target.value)}
              placeholder="e.g. 12+300"
              className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 font-mono text-sm outline-none focus:border-teal-500 focus:ring-2 focus:ring-teal-500/30"
            />
            {ps.error && <p className="mt-1 text-xs font-medium text-red-600">{ps.error}</p>}
          </div>
          <div>
            <label className="mb-1 block text-sm font-semibold text-slate-700">Approved to *</label>
            <input
              value={partialEnd}
              onChange={(e) => setPartialEnd(e.target.value)}
              placeholder="e.g. 12+420"
              className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 font-mono text-sm outline-none focus:border-teal-500 focus:ring-2 focus:ring-teal-500/30"
            />
            {pe.error && <p className="mt-1 text-xs font-medium text-red-600">{pe.error}</p>}
          </div>
        </div>

        {partialValid && (
          <div className="mt-5 space-y-2 rounded-xl border border-slate-200 bg-slate-50 p-4 text-sm">
            <div className="flex items-center justify-between">
              <span className="flex items-center gap-2 font-medium text-emerald-700">
                <CheckCircle2 size={16} /> Will be approved
              </span>
              <span className="font-mono font-semibold text-navy">
                {formatChainage(ps.value)} – {formatChainage(pe.value)} · {((pe.value - ps.value) / 1000).toFixed(2)} km
              </span>
            </div>
            {(Number(rejectedBefore) > 0 || Number(rejectedAfter) > 0) && (
              <div className="flex items-center justify-between">
                <span className="flex items-center gap-2 font-medium text-red-700">
                  <XCircle size={16} /> Will be rejected
                </span>
                <span className="font-mono font-semibold text-navy">
                  {Number(rejectedBefore) > 0 && `${formatChainage(startM)} – ${formatChainage(ps.value)} (${rejectedBefore} km)`}
                  {Number(rejectedBefore) > 0 && Number(rejectedAfter) > 0 && ' · '}
                  {Number(rejectedAfter) > 0 && `${formatChainage(pe.value)} – ${formatChainage(endM)} (${rejectedAfter} km)`}
                </span>
              </div>
            )}
            <div className="pt-1">
              <label className="mb-1 block text-sm font-semibold text-slate-700">Reason *</label>
              <textarea
                value={remarks}
                onChange={(e) => setRemarks(e.target.value)}
                rows={2}
                placeholder="e.g. Balance stretch failed density test"
                className="w-full rounded-lg border border-slate-300 px-3.5 py-2 text-sm outline-none focus:border-teal-500 focus:ring-2 focus:ring-teal-500/30"
              />
            </div>
          </div>
        )}
        {!partialValid && partialStart && partialEnd && (
          <p className="mt-4 text-sm font-medium text-red-600">
            The approved sub-range must lie inside the RFI range
            ({rangeText}) and end after it starts.
          </p>
        )}

        <div className="mt-6 flex justify-end gap-3">
          <button
            onClick={() => setPartialOpen(false)}
            className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            Cancel
          </button>
          <button
            disabled={!partialValid || !remarks.trim() || !!busy}
            onClick={() => {
              runAction('partial-approve', {
                approveStartChainage: partialStart.trim(),
                approveEndChainage: partialEnd.trim(),
                remarks: remarks.trim(),
              });
              setPartialOpen(false);
            }}
            className="rounded-lg bg-teal-600 px-4 py-2 text-sm font-semibold text-white hover:bg-teal-700 disabled:opacity-40"
          >
            {busy === 'partial-approve' ? 'Saving…' : 'Confirm partial approval'}
          </button>
        </div>
      </Modal>
    </div>
  );
}
