import { useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { Plus, Search } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useLayers } from '../hooks/useLayers';
import { rfiApi, packageApi } from '../services/api';
import { StatusBadge, Spinner, ErrorState, EmptyState } from '../components/ui';
import { rfiLayer, rfiPackage, dtoChainageRange, dtoLengthKm } from '../utils/dto';

const STATUSES = ['DRAFT', 'SUBMITTED', 'SCHEDULED', 'INSPECTED', 'APPROVED', 'REJECTED', 'PARTLY_APPROVED'];
const PAGE_SIZE = 10;

export default function RfiList() {
  const { role } = useAuth();
  const { layers } = useLayers();
  const [searchParams, setSearchParams] = useSearchParams();
  const [rfis, setRfis] = useState([]);
  const [packages, setPackages] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [page, setPage] = useState(1);

  const [packageId, setPackageId] = useState(searchParams.get('packageId') || '');
  const [layerId, setLayerId] = useState(searchParams.get('layerId') || '');
  const [status, setStatus] = useState(searchParams.get('status') || '');
  const [mine, setMine] = useState(searchParams.get('mine') === 'true');
  const [query, setQuery] = useState('');

  useEffect(() => {
    let cancelled = false;
    async function load() {
      setLoading(true);
      setError(null);
      try {
        const params = {};
        if (packageId) params.packageId = packageId;
        if (layerId) params.layerId = layerId;
        if (status) params.status = status;
        if (mine) params.mine = true;
        const [list, pkgs] = await Promise.all([
          rfiApi.list(params),
          packageApi.list().catch(() => []),
        ]);
        if (cancelled) return;
        setRfis(list);
        setPackages(pkgs);
        setPage(1);
      } catch (err) {
        if (!cancelled) setError(err.backendMessage || err.message);
      } finally {
        if (!cancelled) setLoading(false);
      }
    }
    load();
    return () => {
      cancelled = true;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [packageId, layerId, status, mine]);

  useEffect(() => {
    const next = new URLSearchParams();
    if (packageId) next.set('packageId', packageId);
    if (layerId) next.set('layerId', layerId);
    if (status) next.set('status', status);
    if (mine) next.set('mine', 'true');
    setSearchParams(next, { replace: true });
  }, [packageId, layerId, status, mine, setSearchParams]);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return rfis;
    return rfis.filter((r) =>
      [r.rfiNumber, r.number, r.description, r.layerName, r.layerCode, r.packageCode, r.packageName, r.createdByName]
        .filter(Boolean)
        .some((v) => String(v).toLowerCase().includes(q)),
    );
  }, [rfis, query]);

  const totalPages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE));
  const pageRows = filtered.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE);
  const canCreate = role === 'CONTRACTOR' || role === 'ADMIN' || role === 'PROJECT_MANAGER';

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-2xl font-extrabold tracking-tight text-navy">RFIs</h1>
          <p className="mt-1 text-sm text-slate-500">
            {role === 'CONTRACTOR' ? 'Your inspection requests, stretch by stretch.' : 'All inspection requests across packages and layers.'}
          </p>
        </div>
        {canCreate && (
          <Link
            to="/rfis/new"
            className="inline-flex items-center gap-2 rounded-lg bg-teal-600 px-4 py-2.5 text-sm font-semibold text-white shadow-card hover:bg-teal-700"
          >
            <Plus size={16} /> New RFI
          </Link>
        )}
      </div>

      {/* Filters */}
      <div className="rounded-xl bg-white p-4 shadow-card ring-1 ring-slate-100">
        <div className="grid gap-3 md:grid-cols-2 lg:grid-cols-5">
          <div className="relative lg:col-span-2">
            <Search size={16} className="absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
            <input
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Search RFI no., description…"
              className="w-full rounded-lg border border-slate-300 py-2.5 pl-9 pr-3 text-sm outline-none focus:border-teal-500 focus:ring-2 focus:ring-teal-500/30"
            />
          </div>
          <select
            value={packageId}
            onChange={(e) => setPackageId(e.target.value)}
            className="rounded-lg border border-slate-300 px-3 py-2.5 text-sm outline-none focus:border-teal-500"
          >
            <option value="">All packages</option>
            {packages.map((p) => (
              <option key={p.id} value={p.id}>{p.name || p.code || `Package ${p.id}`}</option>
            ))}
          </select>
          <select
            value={layerId}
            onChange={(e) => setLayerId(e.target.value)}
            className="rounded-lg border border-slate-300 px-3 py-2.5 text-sm outline-none focus:border-teal-500"
          >
            <option value="">All layers</option>
            {layers.map((l) => (
              <option key={l.id} value={l.id}>{l.name}</option>
            ))}
          </select>
          <select
            value={status}
            onChange={(e) => setStatus(e.target.value)}
            className="rounded-lg border border-slate-300 px-3 py-2.5 text-sm outline-none focus:border-teal-500"
          >
            <option value="">All statuses</option>
            {STATUSES.map((s) => (
              <option key={s} value={s}>{s.replace(/_/g, ' ')}</option>
            ))}
          </select>
        </div>
        {(role === 'ENGINEER' || role === 'PROJECT_MANAGER' || role === 'ADMIN') && (
          <label className="mt-3 inline-flex cursor-pointer items-center gap-2 text-sm font-medium text-slate-700">
            <input
              type="checkbox"
              checked={mine}
              onChange={(e) => setMine(e.target.checked)}
              className="h-4 w-4 rounded border-slate-300 accent-teal-600"
            />
            Only RFIs assigned to me
          </label>
        )}
      </div>

      {loading ? (
        <Spinner label="Loading RFIs…" />
      ) : error ? (
        <ErrorState message={error} onRetry={() => window.location.reload()} />
      ) : filtered.length === 0 ? (
        <EmptyState
          title="No RFIs found"
          subtitle="Try widening the filters, or raise a new RFI for the next stretch."
          action={canCreate ? (
            <Link to="/rfis/new" className="inline-flex items-center gap-2 rounded-lg bg-teal-600 px-4 py-2 text-sm font-semibold text-white hover:bg-teal-700">
              <Plus size={16} /> New RFI
            </Link>
          ) : null}
        />
      ) : (
        <div className="overflow-hidden rounded-xl bg-white shadow-card ring-1 ring-slate-100">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                  <th className="px-4 py-3 font-semibold">RFI No.</th>
                  <th className="px-4 py-3 font-semibold">Package</th>
                  <th className="px-4 py-3 font-semibold">Layer</th>
                  <th className="px-4 py-3 font-semibold">Chainage</th>
                  <th className="px-4 py-3 font-semibold">Length</th>
                  <th className="px-4 py-3 font-semibold">Status</th>
                  <th className="px-4 py-3 font-semibold">Raised</th>
                </tr>
              </thead>
              <tbody>
                {pageRows.map((r) => (
                  <tr key={r.id} className="border-b border-slate-100 last:border-0 hover:bg-slate-50">
                    <td className="px-4 py-3">
                      <Link to={`/rfis/${r.id}`} className="font-semibold text-teal-700 hover:underline">
                        {r.rfiNumber || r.number || `RFI-${r.id}`}
                      </Link>
                    </td>
                    <td className="px-4 py-3 text-slate-600">{rfiPackage(r)}</td>
                    <td className="px-4 py-3 text-slate-600">{rfiLayer(r)}</td>
                    <td className="px-4 py-3 font-mono text-xs text-slate-600">
                      {dtoChainageRange(r)}
                    </td>
                    <td className="px-4 py-3 text-slate-600">
                      {dtoLengthKm(r) != null ? `${dtoLengthKm(r)} km` : '—'}
                    </td>
                    <td className="px-4 py-3"><StatusBadge status={r.status} /></td>
                    <td className="px-4 py-3 text-slate-500">
                      {(r.createdAt || r.created_at || '').slice(0, 10) || '—'}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {totalPages > 1 && (
            <div className="flex items-center justify-between border-t border-slate-200 px-4 py-3 text-sm">
              <span className="text-slate-500">
                Showing {(page - 1) * PAGE_SIZE + 1}–{Math.min(page * PAGE_SIZE, filtered.length)} of {filtered.length}
              </span>
              <div className="flex gap-2">
                <button
                  disabled={page <= 1}
                  onClick={() => setPage((p) => p - 1)}
                  className="rounded-lg border border-slate-300 px-3 py-1.5 font-semibold text-slate-700 disabled:opacity-40 hover:bg-slate-50"
                >
                  Previous
                </button>
                <span className="px-2 py-1.5 font-semibold text-navy">{page} / {totalPages}</span>
                <button
                  disabled={page >= totalPages}
                  onClick={() => setPage((p) => p + 1)}
                  className="rounded-lg border border-slate-300 px-3 py-1.5 font-semibold text-slate-700 disabled:opacity-40 hover:bg-slate-50"
                >
                  Next
                </button>
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
