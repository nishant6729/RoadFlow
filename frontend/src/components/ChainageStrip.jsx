import { useMemo, useState } from 'react';
import { formatChainage, formatChainageRange } from '../utils/chainage';
import { Modal, StatusBadge } from './ui';

/**
 * Horizontal chainage axis, vertical layers, coloured segments.
 * Segments: {layer, startM, endM, status, rfiNumber?, rfiId?}
 * Colours: APPROVED green, under inspection (SUBMITTED/SCHEDULED/INSPECTED)
 * amber/blue, REJECTED red, PARTLY_APPROVED orange, not started grey.
 */
const SEG_COLORS = {
  APPROVED: '#10b981',
  PARTLY_APPROVED: '#f97316',
  SUBMITTED: '#0ea5e9',
  SCHEDULED: '#6366f1',
  INSPECTED: '#f59e0b',
  REJECTED: '#ef4444',
  DRAFT: '#94a3b8',
  OPEN: '#cbd5e1',
  NOT_STARTED: '#cbd5e1',
};

export default function ChainageStrip({ segments = [], layers = [], minM = 0, maxM = 1000, onSegmentClick }) {
  const [selected, setSelected] = useState(null);

  const { orderedLayers, span } = useMemo(() => {
    const present = [...new Set(segments.map((s) => s.layer).filter(Boolean))];
    const ordered = layers.length
      ? layers.filter((l) => present.includes(l)).concat(present.filter((l) => !layers.includes(l)))
      : present;
    return { orderedLayers: ordered, span: Math.max(1, maxM - minM) };
  }, [segments, layers, minM, maxM]);

  if (!segments.length || !orderedLayers.length) return null;

  const pct = (m) => ((m - minM) / span) * 100;
  const rowH = 44;
  const height = orderedLayers.length * rowH + 40;

  const handleClick = (seg) => {
    setSelected(seg);
    if (onSegmentClick) onSegmentClick(seg);
  };

  return (
    <div>
      <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white p-4">
        <div className="min-w-[720px]">
          <div className="mb-2 flex justify-between text-xs font-mono font-semibold text-slate-500">
            <span>{formatChainage(minM)}</span>
            <span className="text-slate-400">chainage (km+m)</span>
            <span>{formatChainage(maxM)}</span>
          </div>
          <div className="relative" style={{ height }}>
            {[0, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100].map((p) => (
              <div
                key={p}
                className="absolute bottom-8 top-0 w-px bg-slate-100"
                style={{ left: `${p}%` }}
              />
            ))}
            {orderedLayers.map((layer) => (
              <div key={layer} className="relative flex items-center" style={{ height: rowH }}>
                <div className="w-28 shrink-0 pr-3 text-right text-xs font-bold text-navy">{layer}</div>
                <div className="relative h-7 flex-1 rounded-md bg-slate-100">
                  {segments
                    .filter((s) => s.layer === layer)
                    .map((s, i) => (
                      <button
                        key={`${s.layer}-${s.startM}-${i}`}
                        onClick={() => handleClick(s)}
                        title={`${layer} · ${formatChainageRange(s.startM, s.endM)} · ${String(s.status).replace(/_/g, ' ')}${s.rfiNumber ? ` · ${s.rfiNumber}` : ''}`}
                        className="absolute top-0 h-full rounded-sm transition hover:opacity-80 hover:ring-2 hover:ring-navy/40"
                        style={{
                          left: `${pct(s.startM)}%`,
                          width: `${Math.max(0.4, pct(s.endM) - pct(s.startM))}%`,
                          background: SEG_COLORS[String(s.status).toUpperCase()] || SEG_COLORS.NOT_STARTED,
                        }}
                      />
                    ))}
                </div>
              </div>
            ))}
            <div className="relative mt-1 flex justify-between text-[11px] font-mono text-slate-400">
              {[0, 0.25, 0.5, 0.75, 1].map((f) => (
                <span key={f}>{formatChainage(Math.round(minM + span * f))}</span>
              ))}
            </div>
          </div>
        </div>
      </div>

      <div className="mt-3 flex flex-wrap gap-4 text-xs font-medium text-slate-600">
        {[
          ['APPROVED', 'Approved'],
          ['INSPECTED', 'Inspected'],
          ['SUBMITTED', 'Submitted'],
          ['SCHEDULED', 'Scheduled'],
          ['PARTLY_APPROVED', 'Partly approved'],
          ['REJECTED', 'Rejected'],
          ['DRAFT', 'Draft'],
          ['NOT_STARTED', 'Not started'],
        ].map(([key, label]) => (
          <span key={key} className="flex items-center gap-1.5">
            <span className="h-3 w-3 rounded-sm" style={{ background: SEG_COLORS[key] }} />
            {label}
          </span>
        ))}
      </div>

      <Modal open={!!selected} onClose={() => setSelected(null)} title="Stretch details">
        {selected && (
          <div className="space-y-3 text-sm">
            <div className="flex items-center gap-3">
              <StatusBadge status={selected.status} />
              <span className="font-semibold text-navy">{selected.layer}</span>
            </div>
            <p className="font-mono text-navy">
              {formatChainageRange(selected.startM, selected.endM)}
              {' · '}
              {((selected.endM - selected.startM) / 1000).toFixed(2)} km
            </p>
            {selected.rfiNumber && (
              <p>
                RFI:{' '}
                {selected.rfiId ? (
                  <a href={`/rfis/${selected.rfiId}`} className="font-semibold text-teal-700 hover:underline">
                    {selected.rfiNumber}
                  </a>
                ) : (
                  <span className="font-semibold text-navy">{selected.rfiNumber}</span>
                )}
              </p>
            )}
          </div>
        )}
      </Modal>
    </div>
  );
}
