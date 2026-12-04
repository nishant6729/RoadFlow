import { useEffect, useMemo, useState } from 'react';
import { useParams, useNavigate, Link } from 'react-router-dom';
import { ArrowLeft, Layers, FileText } from 'lucide-react';
import { packageApi, progressApi, rfiApi } from '../services/api';
import { Spinner, ErrorState, EmptyState, StatusBadge, ProgressBar } from '../components/ui';
import { dtoChainageRange, dtoLengthKm, rfiLayer } from '../utils/dto';

export default function PackageDetail() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [pkg, setPkg] = useState(null);
  const [progress, setProgress] = useState(null); // PackageProgressDto
  const [rfis, setRfis] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const [p, prog, rfiList] = await Promise.all([
        packageApi.get(id),
        progressApi.package(id).catch(() => null),
        rfiApi.list({ packageId: id }).catch(() => []),
      ]);
      setPkg(p);
      setProgress(prog);
      setRfis(rfiList);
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

  const layerRows = useMemo(() => {
    const layers = [...(progress?.layers || [])].sort((a, b) => (a.orderIndex ?? 0) - (b.orderIndex ?? 0));
    return layers.map((lp) => ({
      layer: lp.layerName || lp.layerCode,
      percent: lp.percentComplete ?? (lp.totalKm > 0 ? (lp.approvedKm / lp.totalKm) * 100 : 0),
      approvedKm: lp.approvedKm,
      totalKm: lp.totalKm,
    }));
  }, [progress]);

  const overall = useMemo(() => {
    if (!layerRows.length) return null;
    const approved = layerRows.reduce((s, l) => s + (l.approvedKm || 0), 0);
    const total = layerRows.reduce((s, l) => s + (l.totalKm || 0), 0);
    return total > 0 ? (approved / total) * 100 : null;
  }, [layerRows]);

  if (loading) return <Spinner label="Loading package…" />;
  if (error) return <ErrorState message={error} onRetry={load} />;
  if (!pkg) return <ErrorState message="Package not found." onRetry={() => navigate('/packages')} />;

  return (
    <div className="space-y-5">
      <div>
        <button onClick={() => navigate('/packages')} className="mb-3 inline-flex items-center gap-1.5 text-sm font-semibold text-slate-500 hover:text-navy">
          <ArrowLeft size={15} /> Back to packages
        </button>
        <div className="flex flex-wrap items-center gap-3">
          <h1 className="text-2xl font-extrabold tracking-tight text-navy">{pkg.name || pkg.code || `Package ${pkg.id}`}</h1>
          <StatusBadge status={pkg.active ? 'ACTIVE' : 'INACTIVE'} />
        </div>
        <p className="mt-1 text-sm text-slate-500">
          {pkg.code && <span className="font-mono">{pkg.code} · </span>}
          {pkg.startChainage && pkg.endChainage ? `${pkg.startChainage} – ${pkg.endChainage}` : ''}
        </p>
      </div>

      <div className="grid gap-4 sm:grid-cols-3">
        <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
          <p className="text-sm font-medium text-slate-500">Overall progress</p>
          <p className="mt-2 text-3xl font-bold text-navy">{overall != null ? `${Math.round(overall)}%` : '—'}</p>
          <ProgressBar value={overall ?? 0} className="mt-3" />
        </div>
        <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
          <p className="text-sm font-medium text-slate-500">Total length</p>
          <p className="mt-2 text-3xl font-bold text-navy">
            {pkg.totalKm != null ? `${Number(pkg.totalKm).toFixed(2)} km` : '—'}
          </p>
          {pkg.startChainageM != null && pkg.endChainageM != null && (
            <p className="mt-2 font-mono text-xs text-slate-500">
              {(pkg.startChainageM / 1000).toFixed(3)} km – {(pkg.endChainageM / 1000).toFixed(3)} km
            </p>
          )}
        </div>
        <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
          <p className="text-sm font-medium text-slate-500">RFIs</p>
          <p className="mt-2 text-3xl font-bold text-navy">{rfis.length}</p>
          <p className="mt-2 text-xs text-slate-500">
            {rfis.filter((r) => String(r.status).toUpperCase() === 'APPROVED').length} approved ·{' '}
            {rfis.filter((r) => ['SUBMITTED', 'SCHEDULED', 'INSPECTED'].includes(String(r.status).toUpperCase())).length} in flight
          </p>
        </div>
      </div>

      <div className="grid gap-5 lg:grid-cols-2">
        <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
          <h2 className="mb-4 flex items-center gap-2 text-base font-bold text-navy">
            <Layers size={18} className="text-teal-600" /> Progress per layer
          </h2>
          {layerRows.length === 0 ? (
            <EmptyState title="No layer progress yet" subtitle="Approved RFI stretches will fill this in." />
          ) : (
            <div className="space-y-4">
              {layerRows.map((lp) => (
                <div key={lp.layer}>
                  <div className="mb-1.5 flex justify-between text-sm">
                    <span className="font-semibold text-navy">{lp.layer}</span>
                    <span className="text-slate-500">
                      {Math.round(lp.percent)}%
                      {lp.approvedKm != null && ` · ${Number(lp.approvedKm).toFixed(2)} km approved`}
                    </span>
                  </div>
                  <ProgressBar value={lp.percent} />
                </div>
              ))}
            </div>
          )}
        </div>

        <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
          <h2 className="mb-4 flex items-center gap-2 text-base font-bold text-navy">
            <FileText size={18} className="text-teal-600" /> RFIs on this package
          </h2>
          {rfis.length === 0 ? (
            <EmptyState title="No RFIs yet" subtitle="Raise the first RFI for this package." />
          ) : (
            <div className="space-y-2">
              {rfis.slice(0, 8).map((r) => (
                <Link key={r.id} to={`/rfis/${r.id}`} className="flex flex-wrap items-center gap-3 rounded-lg border border-slate-100 px-4 py-2.5 text-sm hover:bg-slate-50">
                  <span className="font-semibold text-teal-700">{r.rfiNumber || `RFI-${r.id}`}</span>
                  <span className="text-slate-600">{rfiLayer(r)}</span>
                  <span className="font-mono text-xs text-slate-500">{dtoChainageRange(r)} · {dtoLengthKm(r)} km</span>
                  <span className="ml-auto"><StatusBadge status={r.status} /></span>
                </Link>
              ))}
              {rfis.length > 8 && (
                <Link to={`/rfis?packageId=${id}`} className="block pt-2 text-sm font-semibold text-teal-700 hover:underline">
                  View all {rfis.length} RFIs →
                </Link>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
