import { useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { AlertTriangle, Clock, BarChart3 } from 'lucide-react';
import { useLayers } from '../hooks/useLayers';
import { reportApi } from '../services/api';
import { Spinner, ErrorState, EmptyState, StatusBadge } from '../components/ui';

export default function Reports() {
  const [searchParams, setSearchParams] = useSearchParams();
  const initialTab = searchParams.get('tab') === 'overdue' ? 'overdue' : 'stuck';
  const { layers } = useLayers();
  const [tab, setTab] = useState(initialTab);
  const [stuck, setStuck] = useState([]);
  const [overdue, setOverdue] = useState([]);
  const [packageCode, setPackageCode] = useState('');
  const [layerCode, setLayerCode] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError(null);
    Promise.all([
      reportApi.stuckStretches().catch(() => []),
      reportApi.overdueRfis().catch(() => []),
    ])
      .then(([s, o]) => {
        if (!cancelled) {
          setStuck(s);
          setOverdue(o);
        }
      })
      .catch((err) => {
        if (!cancelled) setError(err.backendMessage || err.message);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  // Reports endpoints take no query params — filter client-side.
  const packageCodes = useMemo(
    () => [...new Set([...stuck.map((s) => s.packageCode), ...overdue.map((o) => o.packageCode)].filter(Boolean))],
    [stuck, overdue],
  );
  const filteredStuck = useMemo(
    () => stuck.filter((s) =>
      (!packageCode || s.packageCode === packageCode) &&
      (!layerCode || s.nextLayerCode === layerCode || s.approvedLayerCode === layerCode)),
    [stuck, packageCode, layerCode],
  );
  const filteredOverdue = useMemo(
    () => overdue.filter((o) =>
      (!packageCode || o.packageCode === packageCode) &&
      (!layerCode || o.layerCode === layerCode)),
    [overdue, packageCode, layerCode],
  );

  const switchTab = (t) => {
    setTab(t);
    setSearchParams({ tab: t }, { replace: true });
  };

  const tabBtn = (t, label, count, Icon) => (
    <button
      onClick={() => switchTab(t)}
      className={`flex items-center gap-2 rounded-lg px-4 py-2.5 text-sm font-semibold ${
        tab === t ? 'bg-navy text-white shadow-card' : 'bg-white text-slate-600 ring-1 ring-slate-200 hover:bg-slate-50'
      }`}
    >
      <Icon size={16} />
      {label}
      <span className={`rounded-full px-2 py-0.5 text-xs font-bold ${tab === t ? 'bg-white/20 text-white' : 'bg-slate-100 text-slate-600'}`}>
        {count}
      </span>
    </button>
  );

  return (
    <div className="space-y-5">
      <div>
        <h1 className="flex items-center gap-2 text-2xl font-extrabold tracking-tight text-navy">
          <BarChart3 className="text-teal-600" /> Reports
        </h1>
        <p className="mt-1 text-sm text-slate-500">
          Stretches stuck between layers and RFIs waiting too long — the two lists a PM checks first every morning.
        </p>
      </div>

      <div className="flex flex-wrap items-center gap-3">
        {tabBtn('stuck', 'Stuck stretches', filteredStuck.length, AlertTriangle)}
        {tabBtn('overdue', 'Overdue RFIs', filteredOverdue.length, Clock)}
      </div>

      <div className="flex flex-wrap gap-3 rounded-xl bg-white p-4 shadow-card ring-1 ring-slate-100">
        <div>
          <label className="mb-1 block text-xs font-semibold uppercase tracking-wide text-slate-500">Package</label>
          <select
            value={packageCode}
            onChange={(e) => setPackageCode(e.target.value)}
            className="rounded-lg border border-slate-300 px-3 py-2.5 text-sm outline-none focus:border-teal-500"
          >
            <option value="">All packages</option>
            {packageCodes.map((c) => (
              <option key={c} value={c}>{c}</option>
            ))}
          </select>
        </div>
        <div>
          <label className="mb-1 block text-xs font-semibold uppercase tracking-wide text-slate-500">Layer</label>
          <select
            value={layerCode}
            onChange={(e) => setLayerCode(e.target.value)}
            className="rounded-lg border border-slate-300 px-3 py-2.5 text-sm outline-none focus:border-teal-500"
          >
            <option value="">All layers</option>
            {layers.map((l) => (
              <option key={l.code} value={l.code}>{l.name}</option>
            ))}
          </select>
        </div>
      </div>

      {loading ? (
        <Spinner label="Loading report…" />
      ) : error ? (
        <ErrorState message={error} onRetry={() => window.location.reload()} />
      ) : tab === 'stuck' ? (
        filteredStuck.length === 0 ? (
          <EmptyState title="No stuck stretches" subtitle="Every approved stretch has its next layer underway within 30 days. Good going." />
        ) : (
          <div className="space-y-3">
            {filteredStuck.map((s, i) => (
              <div key={s.packageId + '-' + (s.startChainage || i)} className="rounded-xl border border-amber-200 bg-amber-50/60 p-5 shadow-card">
                <div className="flex flex-wrap items-center gap-3">
                  <AlertTriangle className="text-amber-600" size={20} />
                  <span className="font-bold text-navy">{s.packageCode || `Package ${s.packageId || ''}`}</span>
                  <span className="rounded-full bg-white px-2.5 py-0.5 text-xs font-semibold text-slate-700 ring-1 ring-slate-200">
                    {s.approvedLayerName || s.approvedLayerCode} approved → {s.nextLayerName || s.nextLayerCode} not started
                  </span>
                  <span className="ml-auto rounded-full bg-red-100 px-3 py-1 text-xs font-bold text-red-700 ring-1 ring-red-200">
                    {s.daysSinceApproval != null ? `${s.daysSinceApproval} days since approval` : 'Stuck'}
                  </span>
                </div>
                <div className="mt-3 flex flex-wrap gap-x-6 gap-y-1 text-sm text-slate-600">
                  {s.startChainage && s.endChainage && (
                    <span className="font-mono text-xs">Chainage: {s.startChainage} – {s.endChainage} · {Number(s.lengthKm ?? 0).toFixed(2)} km</span>
                  )}
                  {s.approvedAt && <span>Previous layer approved: {String(s.approvedAt).slice(0, 10)}</span>}
                </div>
              </div>
            ))}
          </div>
        )
      ) : filteredOverdue.length === 0 ? (
        <EmptyState title="No overdue RFIs" subtitle="Nothing has been waiting beyond the expected turnaround." />
      ) : (
        <div className="overflow-hidden rounded-xl bg-white shadow-card ring-1 ring-slate-100">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                  <th className="px-4 py-3 font-semibold">RFI</th>
                  <th className="px-4 py-3 font-semibold">Package</th>
                  <th className="px-4 py-3 font-semibold">Layer</th>
                  <th className="px-4 py-3 font-semibold">Chainage</th>
                  <th className="px-4 py-3 font-semibold">Status</th>
                  <th className="px-4 py-3 font-semibold">Waiting</th>
                </tr>
              </thead>
              <tbody>
                {filteredOverdue.map((r, i) => (
                  <tr key={r.rfiId || i} className="border-b border-slate-100 last:border-0 hover:bg-slate-50">
                    <td className="px-4 py-3">
                      <Link to={`/rfis/${r.rfiId}`} className="font-semibold text-teal-700 hover:underline">
                        {r.rfiNumber || `RFI-${r.rfiId}`}
                      </Link>
                    </td>
                    <td className="px-4 py-3 text-slate-600">{r.packageCode || '—'}</td>
                    <td className="px-4 py-3 text-slate-600">{r.layerCode}</td>
                    <td className="px-4 py-3 font-mono text-xs text-slate-600">
                      {r.startChainage && r.endChainage ? `${r.startChainage} – ${r.endChainage}` : '—'}
                    </td>
                    <td className="px-4 py-3"><StatusBadge status={r.status} /></td>
                    <td className="px-4 py-3">
                      <span className="font-semibold text-red-600">
                        {r.hoursWaiting != null ? `${r.hoursWaiting}h (${Math.floor(r.hoursWaiting / 24)}d ${r.hoursWaiting % 24}h)` : r.lastUpdatedAt ? `since ${String(r.lastUpdatedAt).slice(0, 10)}` : '—'}
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
}
