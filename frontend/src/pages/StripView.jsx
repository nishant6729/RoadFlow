import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { Map as MapIcon } from 'lucide-react';
import { useLayers } from '../hooks/useLayers';
import { progressApi, packageApi, rfiApi, showError } from '../services/api';
import { Spinner, ErrorState, EmptyState, StatusBadge } from '../components/ui';
import ChainageStrip from '../components/ChainageStrip';
import { dtoStartM, dtoEndM, dtoChainageRange, dtoLengthKm, rfiLayer } from '../utils/dto';

export default function StripView() {
  const { layers } = useLayers();
  const [packages, setPackages] = useState([]);
  const [packageId, setPackageId] = useState('');
  const [layerFilter, setLayerFilter] = useState('');
  const [progress, setProgress] = useState(null); // PackageProgressDto
  const [pkg, setPkg] = useState(null);
  const [rfis, setRfis] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [selectedRfis, setSelectedRfis] = useState(null);

  useEffect(() => {
    packageApi
      .list()
      .then((list) => {
        setPackages(list);
        if (list.length > 0) setPackageId(String(list[0].id));
      })
      .catch((err) => showError(err, 'Could not load packages'));
  }, []);

  useEffect(() => {
    if (!packageId) {
      setLoading(false);
      return;
    }
    let cancelled = false;
    setLoading(true);
    setError(null);
    setSelectedRfis(null);
    Promise.all([
      progressApi.stripView(packageId),
      packageApi.get(packageId).catch(() => null),
      rfiApi.list({ packageId }).catch(() => []),
    ])
      .then(([prog, p, rfiList]) => {
        if (cancelled) return;
        setProgress(prog);
        setPkg(p);
        setRfis(rfiList);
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
  }, [packageId]);

  // Unified segments: approved segments from progress + live RFI stretches.
  const segments = useMemo(() => {
    const segs = [];
    (progress?.layers || []).forEach((lp) => {
      (lp.approvedSegments || []).forEach((s) => {
        const startM = dtoStartM(s);
        const endM = dtoEndM(s);
        if (startM == null || endM == null || endM <= startM) return;
        segs.push({
          layer: lp.layerName || lp.layerCode,
          startM,
          endM,
          status: 'APPROVED',
          rfiNumber: null,
          rfiId: null,
        });
      });
    });
    rfis.forEach((r) => {
      const st = String(r.status || '').toUpperCase();
      if (st === 'APPROVED') return; // already covered by approvedSegments
      const startM = dtoStartM(r);
      const endM = dtoEndM(r);
      if (startM == null || endM == null || endM <= startM) return;
      segs.push({
        layer: rfiLayer(r),
        startM,
        endM,
        status: st,
        rfiNumber: r.rfiNumber,
        rfiId: r.id,
      });
    });
    return layerFilter ? segs.filter((s) => s.layer === layerFilter) : segs;
  }, [progress, rfis, layerFilter]);

  const layerNames = useMemo(() => {
    const fromLayers = layers.map((l) => l.name);
    const fromSegs = [...new Set(segments.map((s) => s.layer))];
    return fromLayers.length ? fromLayers : fromSegs;
  }, [layers, segments]);

  const minM = pkg?.startChainageM ?? 0;
  const maxM = pkg?.endChainageM ?? (pkg?.totalKm ? Math.round(pkg.totalKm * 1000) : 1000);

  const handleSegmentClick = (seg) => {
    const match = rfis.filter((r) => {
      if (seg.rfiId) return String(r.id) === String(seg.rfiId);
      const s = dtoStartM(r);
      const e = dtoEndM(r);
      return rfiLayer(r) === seg.layer && s != null && e != null && e > seg.startM && s < seg.endM;
    });
    setSelectedRfis(match);
  };

  return (
    <div className="space-y-5">
      <div>
        <h1 className="flex items-center gap-2 text-2xl font-extrabold tracking-tight text-navy">
          <MapIcon className="text-teal-600" /> Chainage Strip View
        </h1>
        <p className="mt-1 text-sm text-slate-500">
          Every layer along the alignment, stretch by stretch. Green is approved; amber/blue is
          under inspection; red is rejected. Click a coloured segment to see its RFIs.
        </p>
      </div>

      <div className="flex flex-wrap gap-3 rounded-xl bg-white p-4 shadow-card ring-1 ring-slate-100">
        <div>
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
        <div>
          <label className="mb-1 block text-xs font-semibold uppercase tracking-wide text-slate-500">Layer</label>
          <select
            value={layerFilter}
            onChange={(e) => setLayerFilter(e.target.value)}
            className="rounded-lg border border-slate-300 px-3 py-2.5 text-sm outline-none focus:border-teal-500"
          >
            <option value="">All layers</option>
            {layerNames.map((l) => (
              <option key={l} value={l}>{l}</option>
            ))}
          </select>
        </div>
      </div>

      {loading ? (
        <Spinner label="Loading strip view…" />
      ) : error ? (
        <ErrorState message={error} onRetry={() => window.location.reload()} />
      ) : segments.length === 0 ? (
        <EmptyState
          title="No progress data for this package yet"
          subtitle="Once RFIs are raised and approved, their stretches appear here layer by layer."
        />
      ) : (
        <ChainageStrip
          segments={segments}
          layers={layerNames}
          minM={minM}
          maxM={maxM}
          onSegmentClick={handleSegmentClick}
        />
      )}

      {selectedRfis && (
        <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
          <h2 className="mb-3 text-base font-bold text-navy">RFIs on this stretch</h2>
          {selectedRfis.length === 0 ? (
            <EmptyState title="No RFIs found for this stretch" subtitle="This stretch was approved without a linked RFI record, or its RFIs are not visible to you." />
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b border-slate-200 text-xs uppercase tracking-wide text-slate-500">
                    <th className="pb-2 pr-3 font-semibold">RFI</th>
                    <th className="pb-2 pr-3 font-semibold">Layer</th>
                    <th className="pb-2 pr-3 font-semibold">Chainage</th>
                    <th className="pb-2 font-semibold">Status</th>
                  </tr>
                </thead>
                <tbody>
                  {selectedRfis.map((r) => (
                    <tr key={r.id} className="border-b border-slate-100 last:border-0 hover:bg-slate-50">
                      <td className="py-2.5 pr-3">
                        <Link to={`/rfis/${r.id}`} className="font-semibold text-teal-700 hover:underline">
                          {r.rfiNumber || `RFI-${r.id}`}
                        </Link>
                      </td>
                      <td className="py-2.5 pr-3 text-slate-600">{rfiLayer(r)}</td>
                      <td className="py-2.5 pr-3 font-mono text-xs text-slate-600">
                        {dtoChainageRange(r)} · {dtoLengthKm(r)} km
                      </td>
                      <td className="py-2.5"><StatusBadge status={r.status} /></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
