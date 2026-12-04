import { useEffect, useState } from 'react';
import toast from 'react-hot-toast';
import { Users, Layers, Plus, Pencil, Ban, CheckCircle2, Clock, MailCheck, XCircle } from 'lucide-react';
import { adminApi, showError } from '../services/api';
import { useLayers } from '../hooks/useLayers';
import { displayName } from '../utils/dto';
import { Spinner, ErrorState, EmptyState, Modal, RoleBadge } from '../components/ui';
import { ROLE_LABELS } from '../context/AuthContext';

const ROLE_OPTIONS = ['ADMIN', 'PROJECT_MANAGER', 'ENGINEER', 'CONTRACTOR'];

export default function Admin() {
  const [users, setUsers] = useState([]);
  const { layers } = useLayers();
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState({ fullName: '', email: '', role: 'ENGINEER', company: '', password: '' });
  const [saving, setSaving] = useState(false);
  const [query, setQuery] = useState('');

  // ---- pending accounts (awaiting email verification / admin approval) ----
  const [pending, setPending] = useState([]);
  const [pendingLoading, setPendingLoading] = useState(true);
  const [pendingError, setPendingError] = useState(null);
  const [actingId, setActingId] = useState(null);

  const loadPending = () => {
    setPendingLoading(true);
    setPendingError(null);
    adminApi
      .pendingUsers()
      .then((list) => setPending(list))
      .catch((err) => setPendingError(err.backendMessage || err.message))
      .finally(() => setPendingLoading(false));
  };

  useEffect(loadPending, []);

  const handlePendingAction = async (u, action) => {
    setActingId(`${u.id}:${action}`);
    try {
      if (action === 'approve') {
        await adminApi.approveUser(u.id);
        toast.success(`Approved ${displayName(u)}`);
      } else if (action === 'reject') {
        await adminApi.rejectUser(u.id);
        toast.success(`Rejected ${displayName(u)}`);
      } else {
        await adminApi.verifyUser(u.id);
        toast.success(`Marked ${displayName(u)} as verified`);
      }
      loadPending();
      load();
    } catch (err) {
      showError(err, `Could not ${action} this account`);
    } finally {
      setActingId(null);
    }
  };

  const load = () => {
    setLoading(true);
    adminApi.users().catch(() => [])
      .then((u) => {
        setUsers(u);
      })
      .catch((err) => setError(err.backendMessage || err.message))
      .finally(() => setLoading(false));
  };

  useEffect(load, []);

  const openCreate = () => {
    setEditing(null);
    setForm({ fullName: '', email: '', role: 'ENGINEER', company: '', password: '' });
    setFormOpen(true);
  };

  const openEdit = (u) => {
    setEditing(u);
    setForm({ fullName: u.fullName || u.name || '', email: u.email || '', role: u.role || 'ENGINEER', company: u.company || '', password: '' });
    setFormOpen(true);
  };

  const submitForm = async (e) => {
    e.preventDefault();
    if (!form.fullName.trim() || !form.email.trim()) {
      toast.error('Name and email are required');
      return;
    }
    // Backend CreateUserRequest requires a non-blank password for BOTH create and update.
    if (!form.password) {
      toast.error('Password is required (the API requires one even when editing a user)');
      return;
    }
    setSaving(true);
    try {
      const payload = {
        fullName: form.fullName.trim(),
        email: form.email.trim(),
        role: form.role,
        company: form.company.trim() || undefined,
        password: form.password,
      };
      if (editing) {
        await adminApi.updateUser(editing.id, payload);
        toast.success('User updated');
      } else {
        await adminApi.createUser(payload);
        toast.success('User created');
      }
      setFormOpen(false);
      load();
    } catch (err) {
      showError(err, 'Could not save user');
    } finally {
      setSaving(false);
    }
  };

  const toggleActive = async (u) => {
    const active = u.active !== false;
    try {
      await adminApi.updateUser(u.id, { active: !active });
      toast.success(active ? 'User deactivated' : 'User reactivated');
      load();
    } catch (err) {
      showError(err, 'Could not change user status');
    }
  };

  const filtered = users.filter((u) => {
    const q = query.trim().toLowerCase();
    if (!q) return true;
    return [u.fullName, u.name, u.email, u.role, u.company].filter(Boolean).some((v) => String(v).toLowerCase().includes(q));
  });

  const counts = {
    total: users.length,
    contractors: users.filter((u) => String(u.role).toUpperCase().includes('CONTRACTOR')).length,
    engineers: users.filter((u) => String(u.role).toUpperCase().includes('ENGINEER')).length,
    pms: users.filter((u) => String(u.role).toUpperCase().includes('MANAGER')).length,
  };

  const layerList = layers;

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="flex items-center gap-2 text-2xl font-extrabold tracking-tight text-navy">
            <Users className="text-teal-600" /> Admin
          </h1>
          <p className="mt-1 text-sm text-slate-500">Users, roles and layer configuration.</p>
        </div>
        <button
          onClick={openCreate}
          className="inline-flex items-center gap-2 rounded-lg bg-teal-600 px-4 py-2.5 text-sm font-semibold text-white shadow-card hover:bg-teal-700"
        >
          <Plus size={16} /> New user
        </button>
      </div>

      <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
        {[
          { label: 'Total users', value: counts.total },
          { label: 'Contractors', value: counts.contractors },
          { label: 'Engineers', value: counts.engineers },
          { label: 'Project managers', value: counts.pms },
        ].map((s) => (
          <div key={s.label} className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
            <p className="text-sm font-medium text-slate-500">{s.label}</p>
            <p className="mt-2 text-3xl font-bold text-navy">{s.value}</p>
          </div>
        ))}
      </div>

      {loading ? (
        <Spinner label="Loading users…" />
      ) : error ? (
        <ErrorState message={error} onRetry={load} />
      ) : (
        <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
          <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
            <h2 className="text-base font-bold text-navy">User management</h2>
            <input
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Search name, email, role…"
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-teal-500 focus:ring-2 focus:ring-teal-500/30"
            />
          </div>
          {filtered.length === 0 ? (
            <EmptyState title="No users found" subtitle="Try a different search, or create a new user." />
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b border-slate-200 text-xs uppercase tracking-wide text-slate-500">
                    <th className="pb-2 pr-3 font-semibold">Name</th>
                    <th className="pb-2 pr-3 font-semibold">Email</th>
                    <th className="pb-2 pr-3 font-semibold">Role</th>
                    <th className="pb-2 pr-3 font-semibold">Company</th>
                    <th className="pb-2 pr-3 font-semibold">Status</th>
                    <th className="pb-2 font-semibold">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {filtered.map((u) => {
                    const active = u.active !== false;
                    return (
                      <tr key={u.id} className="border-b border-slate-100 last:border-0 hover:bg-slate-50">
                        <td className="py-3 pr-3 font-semibold text-navy">{displayName(u)}</td>
                        <td className="py-3 pr-3 text-slate-600">{u.email}</td>
                        <td className="py-3 pr-3"><RoleBadge role={u.role} /></td>
                        <td className="py-3 pr-3 text-slate-600">{u.company || '—'}</td>
                        <td className="py-3 pr-3">
                          <span className={`inline-flex items-center gap-1 text-xs font-semibold ${active ? 'text-emerald-700' : 'text-slate-500'}`}>
                            {active ? <CheckCircle2 size={14} /> : <Ban size={14} />} {active ? 'Active' : 'Inactive'}
                          </span>
                        </td>
                        <td className="py-3">
                          <div className="flex gap-2">
                            <button onClick={() => openEdit(u)} className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50">
                              <Pencil size={13} /> Edit
                            </button>
                            <button onClick={() => toggleActive(u)} className="rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50">
                              {active ? 'Deactivate' : 'Activate'}
                            </button>
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {/* ---- pending accounts ---- */}
      <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
        <div className="mb-1 flex flex-wrap items-center justify-between gap-3">
          <h2 className="flex items-center gap-2 text-base font-bold text-navy">
            <Clock size={18} className="text-teal-600" /> Pending accounts
            <span className="rounded-full bg-amber-100 px-2 py-0.5 text-xs font-bold text-amber-800">
              {pending.length}
            </span>
          </h2>
          <button onClick={loadPending} className="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50">
            Refresh
          </button>
        </div>
        <p className="mb-4 text-sm text-slate-500">
          New registrations awaiting email verification or admin approval. Approving activates the
          account; rejecting removes it from the queue; Verify marks the email as verified.
        </p>
        {pendingLoading ? (
          <Spinner label="Loading pending accounts…" />
        ) : pendingError ? (
          <ErrorState message={pendingError} onRetry={loadPending} />
        ) : pending.length === 0 ? (
          <EmptyState title="No pending accounts" subtitle="New registrations will appear here for review." />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-slate-200 text-xs uppercase tracking-wide text-slate-500">
                  <th className="pb-2 pr-3 font-semibold">Name</th>
                  <th className="pb-2 pr-3 font-semibold">Email</th>
                  <th className="pb-2 pr-3 font-semibold">Role</th>
                  <th className="pb-2 pr-3 font-semibold">Company</th>
                  <th className="pb-2 pr-3 font-semibold">Status</th>
                  <th className="pb-2 font-semibold">Actions</th>
                </tr>
              </thead>
              <tbody>
                {pending.map((u) => {
                  const verified = u.emailVerified ?? u.verified;
                  const status = String(u.status || u.approvalStatus || 'PENDING').replace(/_/g, ' ');
                  return (
                    <tr key={u.id} className="border-b border-slate-100 last:border-0 hover:bg-slate-50">
                      <td className="py-3 pr-3 font-semibold text-navy">{displayName(u)}</td>
                      <td className="py-3 pr-3 text-slate-600">{u.email}</td>
                      <td className="py-3 pr-3"><RoleBadge role={u.role} /></td>
                      <td className="py-3 pr-3 text-slate-600">{u.company || '—'}</td>
                      <td className="py-3 pr-3">
                        <span className="inline-flex flex-col gap-1 text-xs font-semibold text-amber-800">
                          <span className="inline-flex items-center gap-1">
                            <Clock size={13} /> {status}
                          </span>
                          {verified === false && <span className="text-slate-500">Email not verified</span>}
                        </span>
                      </td>
                      <td className="py-3">
                        <div className="flex flex-wrap gap-2">
                          <button
                            onClick={() => handlePendingAction(u, 'approve')}
                            disabled={actingId != null}
                            className="inline-flex items-center gap-1 rounded-lg bg-teal-600 px-2.5 py-1.5 text-xs font-semibold text-white hover:bg-teal-700 disabled:opacity-60"
                          >
                            <CheckCircle2 size={13} /> {actingId === `${u.id}:approve` ? 'Approving…' : 'Approve'}
                          </button>
                          <button
                            onClick={() => handlePendingAction(u, 'verify')}
                            disabled={actingId != null}
                            className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-60"
                          >
                            <MailCheck size={13} /> {actingId === `${u.id}:verify` ? 'Verifying…' : 'Verify'}
                          </button>
                          <button
                            onClick={() => handlePendingAction(u, 'reject')}
                            disabled={actingId != null}
                            className="inline-flex items-center gap-1 rounded-lg border border-red-300 px-2.5 py-1.5 text-xs font-semibold text-red-700 hover:bg-red-50 disabled:opacity-60"
                          >
                            <XCircle size={13} /> {actingId === `${u.id}:reject` ? 'Rejecting…' : 'Reject'}
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <div className="rounded-xl bg-white p-5 shadow-card ring-1 ring-slate-100">
        <h2 className="mb-1 flex items-center gap-2 text-base font-bold text-navy">
          <Layers size={18} className="text-teal-600" /> Layer configuration
        </h2>
        <p className="mb-4 text-sm text-slate-500">
          Pavement layers must be completed in this order. An RFI for a layer is only accepted once the
          previous layer is approved on that stretch.
        </p>
        <ol className="flex flex-wrap items-center gap-2">
          {layerList.map((l, i) => (
            <li key={l.id ?? l.name} className="flex items-center gap-2">
              <span className="flex items-center gap-2 rounded-full bg-navy px-3.5 py-1.5 text-xs font-bold text-white">
                <span className="flex h-5 w-5 items-center justify-center rounded-full bg-teal-500 text-[11px]">{l.orderIndex ?? i + 1}</span>
                {l.name}
              </span>
              {i < layerList.length - 1 && <span className="text-slate-300">→</span>}
            </li>
          ))}
        </ol>
      </div>

      <Modal open={formOpen} onClose={() => setFormOpen(false)} title={editing ? 'Edit user' : 'New user'}>
        <form onSubmit={submitForm} className="space-y-4">
          <div>
            <label className="mb-1 block text-sm font-semibold text-slate-700">Full name *</label>
            <input value={form.fullName} onChange={(e) => setForm({ ...form, fullName: e.target.value })} className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 text-sm outline-none focus:border-teal-500 focus:ring-2 focus:ring-teal-500/30" />
          </div>
          <div>
            <label className="mb-1 block text-sm font-semibold text-slate-700">Email *</label>
            <input type="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 text-sm outline-none focus:border-teal-500 focus:ring-2 focus:ring-teal-500/30" />
          </div>
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="mb-1 block text-sm font-semibold text-slate-700">Role *</label>
              <select value={form.role} onChange={(e) => setForm({ ...form, role: e.target.value })} className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 text-sm outline-none focus:border-teal-500">
                {ROLE_OPTIONS.map((r) => (
                  <option key={r} value={r}>{ROLE_LABELS[r] || r}</option>
                ))}
              </select>
            </div>
            <div>
              <label className="mb-1 block text-sm font-semibold text-slate-700">Company</label>
              <input value={form.company} onChange={(e) => setForm({ ...form, company: e.target.value })} placeholder="e.g. ABC Constructions" className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 text-sm outline-none focus:border-teal-500 focus:ring-2 focus:ring-teal-500/30" />
            </div>
          </div>
          <div>
            <label className="mb-1 block text-sm font-semibold text-slate-700">
              Password * <span className="font-normal text-slate-400">(required by the API, even when editing)</span>
            </label>
            <input type="password" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} autoComplete="new-password" className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 text-sm outline-none focus:border-teal-500 focus:ring-2 focus:ring-teal-500/30" />
          </div>
          <div className="flex justify-end gap-3 pt-2">
            <button type="button" onClick={() => setFormOpen(false)} className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50">Cancel</button>
            <button type="submit" disabled={saving} className="rounded-lg bg-teal-600 px-4 py-2 text-sm font-semibold text-white hover:bg-teal-700 disabled:opacity-60">
              {saving ? 'Saving…' : editing ? 'Save changes' : 'Create user'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
