import { useEffect, useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import {
  LineChart, Line, BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, Legend, ResponsiveContainer,
} from 'recharts';
import { TrendingUp, Plus } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useLayers } from '../hooks/useLayers';
import { progressApi, packageApi, planApi, showError } from '../services/api';
import { Spinner, ErrorState, EmptyState, Modal } from '../components/ui';

export default function PlannedVsActual() {
  const { role } = useAuth();
  const { layers } = useLayers();
  const [packages, setPackages] = useState([]);
  const [packageId, setPackageId] = useState('');
  const [rows, setRows] = useState([]); // List<PlannedVsActualDto>
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [planOpen, setPlanOpen] = useState(false);
  const [planForm, setPlanForm] = useState({ layerId: '', month: '', plannedCumulativeKm: '' });
  const [savingPlan, setSavingPlan] = useState(false);

  useEffect(() => {
    packageApi.list().then((list) => {
      setPackages(list);
      if (list.length > 0) setPackageId(String(list[0].id));
    }).catch(() => {});
  }, []);

  const load = () => {
    if (!packageId) return;
    setLoading(true);
    setError(null);
    progressApi
      .plannedVsActual(packageId)
      .then((d) => setRows(d))
      .catch((err) => setError(err.backendMessage || err.message))
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    if (packageId) load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [packageId]);

  // Aggregate per-month across layers for the charts.
  const chartRows = useMemo(() => {
    const byMonth = {};
    rows.forEach((r) => {
      const m = r.month || '';
      if (!byMonth[m]) byMonth[m] = { month: m, plannedKm: 0, actualKm: 0, delayDays: 0 };
      byMonth[m].plannedKm += Number(r.plannedCumulativeKm ?? 0);
      byMonth[m].actualKm += Number(r.actualCumulativeKm ?? 0);
      byMonth[m].delayDays = Math.max(byMonth[m].delayDays, Number(r.delayDays ?? 0));
    });
    return Object.values(byMonth).sort((a, b) => (a.month < b.month ? -1 : 1));
  }, [rows]);

  const summary = useMemo(() => {
    if (!chartRows.length) return null;
    const last = chartRows[chartRows.length - 1];
    return {
      planned: last.plannedKm,
      actual: last.actualKm,
      progress: last.plannedKm > 0 ? Math.round((last.actualKm / last.plannedKm) * 100) : null,
      delayDays: last.delayDays,
      variance: (last.actualKm - last.plannedKm).toFixed(2),
    };
  }, [chartRows]);

  const tableRows = useMemo(
    () => [...rows].sort((a, b) => (a.month < b.month ? -1 : a.month > b.month ? 1 : 0)),
    [rows],
  );

  const submitPlan = async (e) => {
    e.preventDefault();
    if (!packageId || !planForm.layerId || !planForm.month || planForm.plannedCumulativeKm === '') {
      toast.error('Package, layer, month and planned km are required');
      return;
    }
    setSavingPlan(true);
    try {
      await planApi.create({
        packageId: Number(packageId),
        layerId: Number(planForm.layerId),
        month: planForm.month, // YYYY-MM (backend enforces this format)
        plannedCumulativeKm: Number(planForm.plannedCumulativeKm),
      });
      toast.success('Monthly plan saved');
      setPlanOpen(false);
      load();
    } catch (err) {
      showError(err, 'Could not save plan');
    } finally {
      setSavingPlan(false);
    }
  };

  const canUploadPlan = role === 'PROJECT_MANAGER' || role === 'ADMIN';

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="flex items-center gap-2 text-2xl font-extrabold tracking-tight text-navy">
            <TrendingUp className="text-teal-600" /> Planned vs Actual
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Month-wise cumulative progress against plan, with delay in days and layer-wise performance.
          </p>
        </div>
        {canUploadPlan && (
          <button
            onClick={() => setPlanOpen(true)}
            className="inline-flex items-center gap-2 rounded-lg bg-teal-600 px-4 py-2.5 text-sm font-semibold text-white shadow-card hover:bg-teal-700"
          >
            <Plus size={16} /> Upload monthly plan
          </button>
        )}
      </div>

      <div className="rounded-xl bg-white p-4 shadow-card ring-1 ring-slate-100">
        <label className="mb-1 block text-xs font-semibold uppercase tracking-wide text-slate-500">Package</label>
        <select
          value={packageId}
          onChange={(e) => setPackageId(e.target.value)}
          className="rounded-lg border border-slate-300 px-3 py-2.5 text-sm outline-none focus:border-teal-500"
        >
          {packages.map((p) => (
            <option key={p.id} value={p.id}>{p.name || p.code || `Package ${p.id}`}</option>
          ))}
        </select>
      </div>

      {loading ? (
        <Spinner label="Loading planned vs actual…" />
      ) : error ? (
        <ErrorState message={error} onRetry={load} />
      ) : rows.length === 0 ? (
        <EmptyState
          title="No plan data yet"
          subtitle="Upload a monthly plan for a package to start comparing planned vs actual progress."
          action={canUploadPlan ? (
            <button onClick={() => setPlanOpen(true)} className="inline-flex items-center gap-2 rounded-lg bg-teal-600 px-4 py-2 text-sm font-semibold text-white hover:bg-teal-700">
              <Plus size={16} /> Upload monthly plan
            </button>
          ) : null}
        />
      ) : (
        <>
          {summary && (
            <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
              {[
                { label: 'Planned (latest month)', value: `${summary.planned.toFixed(2)} km` },
                { label: 'Actual (latest month)', value: `${summary.actual.toFixed(2)} km` },
                { label: 'Progress', value: summary.progress != null ? `${summary.progress}%` : '—' },
                { label: 'Variance', value: `${Number(summary.variance) >= 0 ? '+' : ''}${summary.variance} km`, danger: Number(summary.variance) < 0 },
              ].map((s) => (
                <div key={s.label} className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
                  <p className="text-sm font-medium text-slate-500">{s.label}</p>
                  <p className={`mt-2 text-2xl font-bold ${s.danger ? 'text-red-600' : 'text-navy'}`}>{s.value}</p>
                  {s.label === 'Variance' && summary.delayDays != null && (
                    <p className="mt-1 text-xs text-slate-500">{summary.delayDays} days behind schedule</p>
                  )}
                </div>
              ))}
            </div>
          )}

          <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
            <h2 className="mb-4 text-base font-bold text-navy">Cumulative progress (km)</h2>
            <div className="h-80">
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={chartRows}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                  <XAxis dataKey="month" tick={{ fontSize: 12 }} />
                  <YAxis tick={{ fontSize: 12 }} />
                  <Tooltip />
                  <Legend />
                  <Line type="monotone" dataKey="plannedKm" name="Planned (km)" stroke="#344B68" strokeWidth={2} />
                  <Line type="monotone" dataKey="actualKm" name="Actual (km)" stroke="#14B8A6" strokeWidth={2} />
                </LineChart>
              </ResponsiveContainer>
            </div>
          </div>

          <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
            <h2 className="mb-4 text-base font-bold text-navy">Monthly comparison</h2>
            <div className="h-72">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={chartRows}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                  <XAxis dataKey="month" tick={{ fontSize: 12 }} />
                  <YAxis tick={{ fontSize: 12 }} />
                  <Tooltip />
                  <Legend />
                  <Bar dataKey="plannedKm" name="Planned (km)" fill="#344B68" radius={[4, 4, 0, 0]} />
                  <Bar dataKey="actualKm" name="Actual (km)" fill="#14B8A6" radius={[4, 4, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          </div>

          <div className="overflow-hidden rounded-xl bg-white shadow-card ring-1 ring-slate-100">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b border-slate-200 bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                    <th className="px-4 py-3 font-semibold">Month</th>
                    <th className="px-4 py-3 font-semibold">Layer</th>
                    <th className="px-4 py-3 font-semibold">Planned (km)</th>
                    <th className="px-4 py-3 font-semibold">Actual (km)</th>
                    <th className="px-4 py-3 font-semibold">Variance (km)</th>
                    <th className="px-4 py-3 font-semibold">Delay (days)</th>
                    <th className="px-4 py-3 font-semibold">Status</th>
                  </tr>
                </thead>
                <tbody>
                  {tableRows.map((r, i) => (
                    <tr key={i} className="border-b border-slate-100 last:border-0 hover:bg-slate-50">
                      <td className="px-4 py-3 font-semibold text-navy">{r.month}</td>
                      <td className="px-4 py-3 text-slate-600">{r.layerName || r.layerCode}</td>
                      <td className="px-4 py-3 text-slate-600">{Number(r.plannedCumulativeKm ?? 0).toFixed(2)}</td>
                      <td className="px-4 py-3 text-slate-600">{Number(r.actualCumulativeKm ?? 0).toFixed(2)}</td>
                      <td className={`px-4 py-3 font-semibold ${Number(r.varianceKm ?? 0) < 0 ? 'text-red-600' : 'text-slate-600'}`}>
                        {Number(r.varianceKm ?? 0).toFixed(2)}
                      </td>
                      <td className={`px-4 py-3 font-semibold ${Number(r.delayDays ?? 0) > 0 ? 'text-red-600' : 'text-slate-600'}`}>
                        {r.delayDays ?? '—'}
                      </td>
                      <td className="px-4 py-3">
                        <span className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-semibold ring-1 ring-inset ${
                          r.status === 'BEHIND' ? 'bg-red-100 text-red-800 ring-red-300'
                          : r.status === 'AHEAD' ? 'bg-emerald-100 text-emerald-800 ring-emerald-300'
                          : 'bg-slate-100 text-slate-700 ring-slate-300'
                        }`}>
                          {r.status || '—'}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </>
      )}

      <Modal open={planOpen} onClose={() => setPlanOpen(false)} title="Upload monthly plan">
        <form onSubmit={submitPlan} className="space-y-4">
          <div>
            <label className="mb-1 block text-sm font-semibold text-slate-700">Layer *</label>
            <select
              value={planForm.layerId}
              onChange={(e) => setPlanForm({ ...planForm, layerId: e.target.value })}
              className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 text-sm outline-none focus:border-teal-500"
            >
              <option value="">Select a layer</option>
              {layers.map((l) => (
                <option key={l.id} value={l.id}>{l.name}</option>
              ))}
            </select>
          </div>
          <div>
            <label className="mb-1 block text-sm font-semibold text-slate-700">Month *</label>
            <input
              type="month"
              value={planForm.month}
              onChange={(e) => setPlanForm({ ...planForm, month: e.target.value })}
              className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 text-sm outline-none focus:border-teal-500"
            />
          </div>
          <div>
            <label className="mb-1 block text-sm font-semibold text-slate-700">Planned cumulative km *</label>
            <input
              type="number"
              step="0.01"
              min="0"
              value={planForm.plannedCumulativeKm}
              onChange={(e) => setPlanForm({ ...planForm, plannedCumulativeKm: e.target.value })}
              placeholder="e.g. 12.5"
              className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 text-sm outline-none focus:border-teal-500"
            />
          </div>
          <div className="flex justify-end gap-3 pt-2">
            <button type="button" onClick={() => setPlanOpen(false)} className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50">
              Cancel
            </button>
            <button type="submit" disabled={savingPlan} className="rounded-lg bg-teal-600 px-4 py-2 text-sm font-semibold text-white hover:bg-teal-700 disabled:opacity-60">
              {savingPlan ? 'Saving…' : 'Save plan'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
