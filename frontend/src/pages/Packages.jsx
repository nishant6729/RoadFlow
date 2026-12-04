import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { Package as PackageIcon, Plus } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { packageApi, progressApi, showError } from '../services/api';
import { Spinner, ErrorState, EmptyState, StatusBadge, ProgressBar, Modal } from '../components/ui';
import { parseChainage, formatChainage } from '../utils/chainage';
import toast from 'react-hot-toast';

export default function Packages() {
  const { role } = useAuth();
  const [packages, setPackages] = useState([]);
  const [overview, setOverview] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState({ name: '', code: '', startChainage: '', endChainage: '' });
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);

  const load = () => {
    setLoading(true);
    Promise.all([
      packageApi.list(),
      progressApi.overview().catch(() => []),
    ])
      .then(([pkgs, ov]) => {
        setPackages(pkgs);
        setOverview(ov);
      })
      .catch((err) => setError(err.backendMessage || err.message))
      .finally(() => setLoading(false));
  };

  useEffect(load, []);

  const progressByPackage = useMemo(() => {
    const map = {};
    overview.forEach((p) => {
      let approved = 0;
      let total = 0;
      (p.layers || []).forEach((l) => {
        approved += l.approvedKm || 0;
        total += l.totalKm || 0;
      });
      map[p.packageId] = total > 0 ? (approved / total) * 100 : null;
    });
    return map;
  }, [overview]);

  const isAdmin = role === 'ADMIN';

  const openCreate = () => {
    setEditing(null);
    setForm({ name: '', code: '', startChainage: '', endChainage: '' });
    setFormError('');
    setFormOpen(true);
  };

  const openEdit = (p) => {
    setEditing(p);
    setForm({
      name: p.name || '',
      code: p.code || '',
      startChainage: p.startChainage || '',
      endChainage: p.endChainage || '',
    });
    setFormError('');
    setFormOpen(true);
  };

  const submitForm = async (e) => {
    e.preventDefault();
    if (!form.name.trim() || !form.code.trim()) {
      setFormError('Package name and code are required');
      return;
    }
    const s = parseChainage(form.startChainage);
    const en = parseChainage(form.endChainage);
    if (s.error || en.error) {
      setFormError(s.error || en.error);
      return;
    }
    if (en.value <= s.value) {
      setFormError('End chainage must be greater than start chainage');
      return;
    }
    setSaving(true);
    try {
      // Backend takes chainage as "km+m" strings.
      const payload = {
        code: form.code.trim(),
        name: form.name.trim(),
        startChainage: form.startChainage.trim(),
        endChainage: form.endChainage.trim(),
      };
      if (editing) {
        await packageApi.update(editing.id, payload);
        toast.success('Package updated');
      } else {
        await packageApi.create(payload);
        toast.success('Package created');
      }
      setFormOpen(false);
      load();
    } catch (err) {
      showError(err, 'Could not save package');
    } finally {
      setSaving(false);
    }
  };

  const toggleActive = async (p) => {
    try {
      if (p.active) await packageApi.deactivate(p.id);
      else await packageApi.activate(p.id);
      toast.success(p.active ? 'Package deactivated' : 'Package activated');
      load();
    } catch (err) {
      showError(err, 'Could not change package status');
    }
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="flex items-center gap-2 text-2xl font-extrabold tracking-tight text-navy">
            <PackageIcon className="text-teal-600" /> Packages
          </h1>
          <p className="mt-1 text-sm text-slate-500">Road packages and their layer-wise progress.</p>
        </div>
        {isAdmin && (
          <button
            onClick={openCreate}
            className="inline-flex items-center gap-2 rounded-lg bg-teal-600 px-4 py-2.5 text-sm font-semibold text-white shadow-card hover:bg-teal-700"
          >
            <Plus size={16} /> New package
          </button>
        )}
      </div>

      {loading ? (
        <Spinner label="Loading packages…" />
      ) : error ? (
        <ErrorState message={error} onRetry={load} />
      ) : packages.length === 0 ? (
        <EmptyState
          title="No packages yet"
          subtitle="Packages are created by an admin — each one is a road stretch with its own chainage range."
          action={isAdmin ? (
            <button onClick={openCreate} className="inline-flex items-center gap-2 rounded-lg bg-teal-600 px-4 py-2 text-sm font-semibold text-white hover:bg-teal-700">
              <Plus size={16} /> New package
            </button>
          ) : null}
        />
      ) : (
        <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
          {packages.map((p) => {
            const progress = progressByPackage[p.id];
            return (
              <div key={p.id} className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <Link to={`/packages/${p.id}`} className="text-base font-bold text-navy hover:text-teal-700 hover:underline">
                      {p.name || p.code || `Package ${p.id}`}
                    </Link>
                    {p.code && <p className="text-xs font-mono text-slate-400">{p.code}</p>}
                  </div>
                  <StatusBadge status={p.active ? 'ACTIVE' : 'INACTIVE'} />
                </div>
                <div className="mt-4 space-y-1.5 text-sm text-slate-600">
                  <p>Total length: <strong className="text-navy">{Number(p.totalKm ?? 0).toFixed(2)} km</strong></p>
                  {p.startChainage && p.endChainage && (
                    <p className="font-mono text-xs">
                      {p.startChainage} – {p.endChainage}
                    </p>
                  )}
                </div>
                {progress != null && (
                  <div className="mt-4">
                    <div className="mb-1.5 flex justify-between text-xs font-semibold">
                      <span className="text-slate-500">Overall progress</span>
                      <span className="text-navy">{Math.round(progress)}%</span>
                    </div>
                    <ProgressBar value={progress} />
                  </div>
                )}
                <div className="mt-4 flex flex-wrap gap-2 border-t border-slate-100 pt-4">
                  <Link to={`/packages/${p.id}`} className="rounded-lg bg-navy px-3.5 py-2 text-xs font-semibold text-white hover:bg-slateblue">
                    View details
                  </Link>
                  <Link to="/strip-view" className="rounded-lg border border-slate-300 px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50">
                    Strip view
                  </Link>
                  {isAdmin && (
                    <>
                      <button onClick={() => openEdit(p)} className="rounded-lg border border-slate-300 px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50">
                        Edit
                      </button>
                      <button onClick={() => toggleActive(p)} className="rounded-lg border border-slate-300 px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50">
                        {p.active ? 'Deactivate' : 'Activate'}
                      </button>
                    </>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      )}

      <Modal open={formOpen} onClose={() => setFormOpen(false)} title={editing ? 'Edit package' : 'New package'}>
        <form onSubmit={submitForm} className="space-y-4">
          <div>
            <label className="mb-1 block text-sm font-semibold text-slate-700">Name *</label>
            <input value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} placeholder="e.g. NH-48 Section A" className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 text-sm outline-none focus:border-teal-500 focus:ring-2 focus:ring-teal-500/30" />
          </div>
          <div>
            <label className="mb-1 block text-sm font-semibold text-slate-700">Code *</label>
            <input value={form.code} onChange={(e) => setForm({ ...form, code: e.target.value })} placeholder="e.g. PKG-1" className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 text-sm outline-none focus:border-teal-500 focus:ring-2 focus:ring-teal-500/30" />
          </div>
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="mb-1 block text-sm font-semibold text-slate-700">Start chainage *</label>
              <input value={form.startChainage} onChange={(e) => setForm({ ...form, startChainage: e.target.value })} placeholder="0+000" className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 font-mono text-sm outline-none focus:border-teal-500 focus:ring-2 focus:ring-teal-500/30" />
            </div>
            <div>
              <label className="mb-1 block text-sm font-semibold text-slate-700">End chainage *</label>
              <input value={form.endChainage} onChange={(e) => setForm({ ...form, endChainage: e.target.value })} placeholder="25+000" className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 font-mono text-sm outline-none focus:border-teal-500 focus:ring-2 focus:ring-teal-500/30" />
            </div>
          </div>
          {formError && <p className="text-sm font-medium text-red-600">{formError}</p>}
          <p className="text-xs text-slate-400">Chainage uses km+m format, e.g. 0+000 to 25+000.</p>
          <div className="flex justify-end gap-3 pt-2">
            <button type="button" onClick={() => setFormOpen(false)} className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50">Cancel</button>
            <button type="submit" disabled={saving} className="rounded-lg bg-teal-600 px-4 py-2 text-sm font-semibold text-white hover:bg-teal-700 disabled:opacity-60">
              {saving ? 'Saving…' : editing ? 'Save changes' : 'Create package'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
