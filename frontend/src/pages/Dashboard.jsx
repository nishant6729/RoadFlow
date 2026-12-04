import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  FileText, Clock, CheckCircle2, XCircle, AlertTriangle, Plus, Layers,
  Users, Package, ClipboardList, CalendarClock, TrendingUp, ArrowRight,
} from 'lucide-react';
import {
  BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer,
  LineChart, Line, Legend, PieChart, Pie, Cell,
} from 'recharts';
import { useAuth } from '../context/AuthContext';
import { rfiApi, progressApi, reportApi, adminApi, showError } from '../services/api';
import { StatCard, Spinner, ErrorState, EmptyState, StatusBadge, ProgressBar } from '../components/ui';
import { displayName, rfiLayer, rfiPackage, dtoChainageRange } from '../utils/dto';

const PIE_COLORS = {
  APPROVED: '#10b981',
  REJECTED: '#ef4444',
  PARTLY_APPROVED: '#f97316',
  SUBMITTED: '#0ea5e9',
  SCHEDULED: '#6366f1',
  INSPECTED: '#f59e0b',
  DRAFT: '#94a3b8',
};

function countByStatus(rfis) {
  const counts = {};
  rfis.forEach((r) => {
    const s = String(r.status || 'DRAFT').toUpperCase();
    counts[s] = (counts[s] || 0) + 1;
  });
  return counts;
}

function trendByDay(rfis) {
  const map = {};
  rfis.forEach((r) => {
    const d = (r.createdAt || r.created_at || '').slice(0, 10);
    if (!d) return;
    map[d] = (map[d] || 0) + 1;
  });
  return Object.entries(map)
    .sort(([a], [b]) => (a < b ? -1 : 1))
    .slice(-14)
    .map(([date, count]) => ({ date: date.slice(5), count }));
}

function RfiMiniTable({ rfis, emptyTitle }) {
  if (!rfis || rfis.length === 0) {
    return <EmptyState title={emptyTitle} subtitle="No RFIs match this view right now." />;
  }
  return (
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
          {rfis.slice(0, 6).map((r) => {
            const id = r.id ?? r.rfiId;
            return (
              <tr key={id} className="border-b border-slate-100 last:border-0 hover:bg-slate-50">
                <td className="py-2.5 pr-3">
                  <Link to={`/rfis/${id}`} className="font-semibold text-teal-700 hover:underline">
                    {r.rfiNumber || r.number || `RFI-${id}`}
                  </Link>
                </td>
                <td className="py-2.5 pr-3 text-slate-600">{rfiLayer(r)}</td>
                <td className="py-2.5 pr-3 font-mono text-xs text-slate-600">
                  {dtoChainageRange(r)}
                </td>
                <td className="py-2.5"><StatusBadge status={r.status} /></td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}

function SectionCard({ title, subtitle, action, children }) {
  return (
    <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
      <div className="mb-4 flex items-start justify-between gap-3">
        <div>
          <h3 className="text-base font-bold text-navy">{title}</h3>
          {subtitle && <p className="mt-0.5 text-xs text-slate-500">{subtitle}</p>}
        </div>
        {action}
      </div>
      {children}
    </div>
  );
}

function ViewAllLink({ to }) {
  return (
    <Link to={to} className="inline-flex items-center gap-1 text-xs font-semibold text-teal-700 hover:underline">
      View all <ArrowRight size={13} />
    </Link>
  );
}

export default function Dashboard() {
  const { role, user } = useAuth();
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [rfis, setRfis] = useState([]);
  const [overview, setOverview] = useState([]); // List<PackageProgressDto>
  const [overdue, setOverdue] = useState([]);
  const [stuck, setStuck] = useState([]);
  const [adminStats, setAdminStats] = useState(null);
  const [pva, setPva] = useState([]);

  useEffect(() => {
    let cancelled = false;
    async function load() {
      setLoading(true);
      setError(null);
      try {
        const mine = role === 'CONTRACTOR' || role === 'ENGINEER';
        const [rfiList, ov, od, st] = await Promise.all([
          rfiApi.list(mine ? { mine: true } : {}).catch(() => []),
          progressApi.overview().catch(() => []),
          reportApi.overdueRfis().catch(() => []),
          reportApi.stuckStretches().catch(() => []),
        ]);
        if (cancelled) return;
        setRfis(rfiList);
        setOverview(ov);
        setOverdue(od);
        setStuck(st);
        if (role === 'ADMIN') {
          const dash = await adminApi.dashboard().catch(() => null);
          if (!cancelled) setAdminStats(dash);
        }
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
  }, [role]);

  // PM planned-vs-actual needs a package; use the first package from overview.
  useEffect(() => {
    if (role !== 'PROJECT_MANAGER' || overview.length === 0) return;
    progressApi.plannedVsActual(overview[0].packageId).then(setPva).catch(() => {});
  }, [role, overview]);

  const counts = useMemo(() => countByStatus(rfis), [rfis]);
  const trend = useMemo(() => trendByDay(rfis), [rfis]);
  const statusPie = useMemo(
    () =>
      Object.entries(counts).map(([name, value]) => ({
        name: name.replace(/_/g, ' '),
        value,
        fill: PIE_COLORS[name] || '#94a3b8',
      })),
    [counts],
  );
  const pending = (counts.SUBMITTED || 0) + (counts.SCHEDULED || 0) + (counts.INSPECTED || 0);

  // Aggregate layer-wise progress across all packages.
  const { layerProgress, overallProgress } = useMemo(() => {
    const byLayer = {};
    let approvedTotal = 0;
    let totalTotal = 0;
    overview.forEach((pkg) => {
      (pkg.layers || []).forEach((lp) => {
        const key = lp.layerName || lp.layerCode;
        if (!byLayer[key]) byLayer[key] = { layer: key, approvedKm: 0, totalKm: 0, orderIndex: lp.orderIndex ?? 99 };
        byLayer[key].approvedKm += lp.approvedKm || 0;
        byLayer[key].totalKm += lp.totalKm || 0;
        approvedTotal += lp.approvedKm || 0;
        totalTotal += lp.totalKm || 0;
      });
    });
    const layerProgress = Object.values(byLayer)
      .sort((a, b) => a.orderIndex - b.orderIndex)
      .map((l) => ({
        ...l,
        percent: l.totalKm > 0 ? (l.approvedKm / l.totalKm) * 100 : 0,
      }));
    return {
      layerProgress,
      overallProgress: totalTotal > 0 ? (approvedTotal / totalTotal) * 100 : null,
    };
  }, [overview]);

  const pvaRows = useMemo(() => {
    const byMonth = {};
    pva.forEach((r) => {
      const m = r.month || '';
      if (!byMonth[m]) byMonth[m] = { month: m, plannedKm: 0, actualKm: 0 };
      byMonth[m].plannedKm += Number(r.plannedCumulativeKm ?? 0);
      byMonth[m].actualKm += Number(r.actualCumulativeKm ?? 0);
    });
    return Object.values(byMonth).sort((a, b) => (a.month < b.month ? -1 : 1));
  }, [pva]);

  if (loading) return <Spinner label="Loading dashboard…" />;
  if (error) return <ErrorState message={error} onRetry={() => window.location.reload()} />;

  const greeting = `Welcome back, ${displayName(user).split(' ')[0] || 'there'}`;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-2xl font-extrabold tracking-tight text-navy">{greeting}</h1>
          <p className="mt-1 text-sm text-slate-500">
            {role === 'CONTRACTOR' && 'Track your RFIs and raise new ones for the next stretch.'}
            {role === 'ENGINEER' && 'Inspections waiting on you, and the stretches that need a decision.'}
            {role === 'PROJECT_MANAGER' && 'Overall progress, delays and stretches stuck between layers.'}
            {role === 'ADMIN' && 'System health, users, packages and platform activity.'}
          </p>
        </div>
        {(role === 'CONTRACTOR' || role === 'ENGINEER') && (
          <Link
            to="/rfis/new"
            className="inline-flex items-center gap-2 rounded-lg bg-teal-600 px-4 py-2.5 text-sm font-semibold text-white shadow-card hover:bg-teal-700"
          >
            <Plus size={16} /> New RFI
          </Link>
        )}
      </div>

      {/* ---- stat row ---- */}
      <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
        {role === 'ADMIN' && (
          <>
            <StatCard icon={Users} label="Total Users" value={adminStats?.totalUsers ?? '—'} accent="bg-navy" />
            <StatCard icon={Package} label="Packages" value={adminStats?.totalPackages ?? overview.length} accent="bg-slateblue" />
            <StatCard icon={FileText} label="Total RFIs" value={adminStats?.totalRfis ?? rfis.length} accent="bg-teal-500" />
            <StatCard icon={AlertTriangle} label="Overdue RFIs" value={overdue.length} accent="bg-red-500" />
          </>
        )}
        {role === 'PROJECT_MANAGER' && (
          <>
            <StatCard icon={TrendingUp} label="Overall Progress" value={overallProgress != null ? `${Math.round(overallProgress)}%` : '—'} accent="bg-teal-500" />
            <StatCard icon={FileText} label="Total RFIs" value={rfis.length} accent="bg-navy" />
            <StatCard icon={Clock} label="RFIs pending > 48h" value={overdue.length} sub={`${pending} in flight overall`} accent="bg-amber-500" />
            <StatCard icon={AlertTriangle} label="Stuck stretches" value={stuck.length} accent="bg-red-500" />
          </>
        )}
        {role === 'ENGINEER' && (
          <>
            <StatCard icon={ClipboardList} label="Assigned RFIs" value={rfis.length} accent="bg-navy" />
            <StatCard icon={CalendarClock} label="Pending inspections" value={(counts.SUBMITTED || 0) + (counts.SCHEDULED || 0)} accent="bg-amber-500" />
            <StatCard icon={AlertTriangle} label="Overdue RFIs" value={overdue.length} accent="bg-red-500" />
            <StatCard icon={CheckCircle2} label="Approved" value={counts.APPROVED || 0} accent="bg-emerald-500" />
          </>
        )}
        {role === 'CONTRACTOR' && (
          <>
            <StatCard icon={FileText} label="My RFIs" value={rfis.length} accent="bg-navy" />
            <StatCard icon={Clock} label="Pending" value={pending} accent="bg-amber-500" />
            <StatCard icon={CheckCircle2} label="Approved" value={counts.APPROVED || 0} accent="bg-emerald-500" />
            <StatCard icon={XCircle} label="Rejected / Partly" value={(counts.REJECTED || 0) + (counts.PARTLY_APPROVED || 0)} accent="bg-red-500" />
          </>
        )}
      </div>

      {/* ---- PM/Admin: layer-wise progress ---- */}
      {(role === 'PROJECT_MANAGER' || role === 'ADMIN') && (
        <SectionCard title="Layer-wise progress" subtitle="Approved length as a share of each layer's total scope, across all packages.">
          {layerProgress.length === 0 ? (
            <EmptyState title="No progress data yet" subtitle="Once RFIs are approved, layer progress appears here." />
          ) : (
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {layerProgress.map((lp) => (
                <div key={lp.layer} className="rounded-lg border border-slate-100 bg-slate-50/60 p-4">
                  <div className="flex items-center justify-between">
                    <span className="flex items-center gap-2 text-sm font-semibold text-navy">
                      <Layers size={15} className="text-teal-600" /> {lp.layer}
                    </span>
                    <span className="text-sm font-bold text-navy">{Math.round(lp.percent)}%</span>
                  </div>
                  <ProgressBar value={lp.percent} className="mt-3" />
                  <p className="mt-2 text-xs text-slate-500">
                    {lp.approvedKm.toFixed(2)} km approved of {lp.totalKm.toFixed(2)} km
                  </p>
                </div>
              ))}
            </div>
          )}
        </SectionCard>
      )}

      <div className="grid gap-6 lg:grid-cols-2">
        {/* Submission trend */}
        <SectionCard title="Submission trend" subtitle="RFIs raised per day (last 14 days)." action={<ViewAllLink to="/rfis" />}>
          {trend.length === 0 ? (
            <EmptyState title="No submissions yet" subtitle="Raise your first RFI to see the trend here." />
          ) : (
            <div className="h-64">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={trend}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                  <XAxis dataKey="date" tick={{ fontSize: 12 }} />
                  <YAxis allowDecimals={false} tick={{ fontSize: 12 }} />
                  <Tooltip />
                  <Bar dataKey="count" fill="#14B8A6" radius={[4, 4, 0, 0]} name="RFIs" />
                </BarChart>
              </ResponsiveContainer>
            </div>
          )}
        </SectionCard>

        {/* Status mix */}
        <SectionCard title="RFI status mix" subtitle="Where your RFIs stand right now.">
          {statusPie.length === 0 ? (
            <EmptyState title="No RFIs yet" />
          ) : (
            <div className="flex h-64 items-center gap-4">
              <div className="h-full flex-1">
                <ResponsiveContainer width="100%" height="100%">
                  <PieChart>
                    <Pie data={statusPie} dataKey="value" nameKey="name" innerRadius={55} outerRadius={85} paddingAngle={2}>
                      {statusPie.map((entry) => (
                        <Cell key={entry.name} fill={entry.fill} />
                      ))}
                    </Pie>
                    <Tooltip />
                  </PieChart>
                </ResponsiveContainer>
              </div>
              <ul className="space-y-2 text-sm">
                {statusPie.map((s) => (
                  <li key={s.name} className="flex items-center gap-2">
                    <span className="h-3 w-3 rounded-sm" style={{ background: s.fill }} />
                    <span className="text-slate-600">{s.name}</span>
                    <span className="ml-auto font-bold text-navy">{s.value}</span>
                  </li>
                ))}
              </ul>
            </div>
          )}
        </SectionCard>
      </div>

      {/* PM: planned vs actual */}
      {role === 'PROJECT_MANAGER' && pvaRows.length > 0 && (
        <SectionCard
          title="Planned vs Actual"
          subtitle="Cumulative progress against the monthly plan."
          action={<ViewAllLink to="/planned-vs-actual" />}
        >
          <div className="h-72">
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={pvaRows}>
                <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                <XAxis dataKey="month" tick={{ fontSize: 12 }} />
                <YAxis tick={{ fontSize: 12 }} />
                <Tooltip />
                <Legend />
                <Line type="monotone" dataKey="plannedKm" name="Planned (km)" stroke="#344B68" strokeWidth={2} dot={false} />
                <Line type="monotone" dataKey="actualKm" name="Actual (km)" stroke="#14B8A6" strokeWidth={2} dot={false} />
              </LineChart>
            </ResponsiveContainer>
          </div>
        </SectionCard>
      )}

      <div className="grid gap-6 lg:grid-cols-2">
        <SectionCard
          title={role === 'CONTRACTOR' ? 'My recent RFIs' : 'Recent RFIs'}
          subtitle="Latest activity across RFIs."
          action={<ViewAllLink to="/rfis" />}
        >
          <RfiMiniTable rfis={rfis} emptyTitle="No RFIs yet" />
        </SectionCard>

        <SectionCard
          title="Overdue RFIs"
          subtitle="Submitted and waiting beyond the expected turnaround."
          action={<ViewAllLink to="/reports?tab=overdue" />}
        >
          <RfiMiniTable rfis={overdue} emptyTitle="Nothing overdue" />
        </SectionCard>
      </div>

      {(role === 'PROJECT_MANAGER' || role === 'ADMIN') && stuck.length > 0 && (
        <SectionCard
          title="Stuck stretches"
          subtitle="Next layer not started within 30 days of the previous layer's approval."
          action={<ViewAllLink to="/reports?tab=stuck" />}
        >
          <div className="space-y-3">
            {stuck.slice(0, 5).map((s, i) => (
              <div key={s.packageId + '-' + i} className="flex flex-wrap items-center gap-3 rounded-lg border border-amber-200 bg-amber-50 px-4 py-3 text-sm">
                <AlertTriangle size={16} className="shrink-0 text-amber-600" />
                <span className="font-semibold text-navy">{s.packageCode || `Package ${s.packageId || ''}`}</span>
                <span className="text-slate-600">{s.approvedLayerName || s.approvedLayerCode} approved → {s.nextLayerName || s.nextLayerCode} not started</span>
                <span className="font-mono text-xs text-slate-600">
                  {s.startChainage && s.endChainage ? `${s.startChainage} – ${s.endChainage}` : ''}
                </span>
                <span className="ml-auto text-xs font-semibold text-amber-700">
                  {s.daysSinceApproval != null ? `${s.daysSinceApproval} days since approval` : ''}
                </span>
              </div>
            ))}
          </div>
        </SectionCard>
      )}
    </div>
  );
}
