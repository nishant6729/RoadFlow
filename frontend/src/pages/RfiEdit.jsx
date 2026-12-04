import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import toast from 'react-hot-toast';
import { ArrowLeft } from 'lucide-react';
import { useLayers } from '../hooks/useLayers';
import { rfiApi, packageApi, showError } from '../services/api';
import { parseChainage, validateChainageRange, formatChainage, lengthKm } from '../utils/chainage';
import { Spinner, ErrorState } from '../components/ui';

/** Edit a DRAFT RFI. Only reachable for drafts (the detail page gates the link). */
export default function RfiEdit() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { layers } = useLayers();
  const [packages, setPackages] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  const [packageId, setPackageId] = useState('');
  const [layerId, setLayerId] = useState('');
  const [startText, setStartText] = useState('');
  const [endText, setEndText] = useState('');
  const [description, setDescription] = useState('');
  const [errors, setErrors] = useState({});

  useEffect(() => {
    let cancelled = false;
    Promise.all([
      rfiApi.get(id),
      packageApi.list().catch(() => []),
    ])
      .then(([rfi, pkgs]) => {
        if (cancelled) return;
        setPackages(pkgs);
        setPackageId(String(rfi.packageId ?? rfi.package?.id ?? ''));
        setLayerId(String(rfi.layerId ?? ''));
        // Backend stores chainage as "km+m" strings already.
        setStartText(rfi.startChainage || formatChainage(rfi.startChainageM));
        setEndText(rfi.endChainage || formatChainage(rfi.endChainageM));
        setDescription(rfi.description || '');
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
  }, [id]);

  const startParsed = parseChainage(startText);
  const endParsed = parseChainage(endText);
  const rangeError = startText && endText ? validateChainageRange(startText, endText) : null;
  const length = !startParsed.error && !endParsed.error && endParsed.value > startParsed.value
    ? lengthKm(startParsed.value, endParsed.value)
    : null;

  const handleSubmit = async (e) => {
    e.preventDefault();
    const nextErrors = {};
    if (!packageId) nextErrors.packageId = 'Select a package';
    if (startParsed.error) nextErrors.startChainage = startParsed.error;
    if (endParsed.error) nextErrors.endChainage = endParsed.error;
    if (!startParsed.error && !endParsed.error && endParsed.value <= startParsed.value) {
      nextErrors.endChainage = 'End chainage must be greater than start chainage';
    }
    if (!description.trim()) nextErrors.description = 'Describe the work to be inspected';
    setErrors(nextErrors);
    if (Object.keys(nextErrors).length > 0) return;

    setSubmitting(true);
    try {
      await rfiApi.update(id, {
        packageId: Number(packageId),
        layerId: Number(layerId),
        startChainage: startText.trim(),
        endChainage: endText.trim(),
        description: description.trim(),
      });
      toast.success('Draft updated');
      navigate(`/rfis/${id}`);
    } catch (err) {
      showError(err, 'Could not update RFI');
    } finally {
      setSubmitting(false);
    }
  };

  const inputCls = (hasError) =>
    `w-full rounded-lg border px-3.5 py-2.5 text-sm outline-none focus:ring-2 ${
      hasError
        ? 'border-red-400 focus:border-red-500 focus:ring-red-500/20'
        : 'border-slate-300 focus:border-teal-500 focus:ring-teal-500/30'
    }`;

  if (loading) return <Spinner label="Loading RFI…" />;
  if (error) return <ErrorState message={error} onRetry={() => window.location.reload()} />;

  return (
    <div className="mx-auto max-w-3xl space-y-5">
      <div>
        <button onClick={() => navigate(`/rfis/${id}`)} className="mb-3 inline-flex items-center gap-1.5 text-sm font-semibold text-slate-500 hover:text-navy">
          <ArrowLeft size={15} /> Back to RFI
        </button>
        <h1 className="text-2xl font-extrabold tracking-tight text-navy">Edit draft RFI</h1>
        <p className="mt-1 text-sm text-slate-500">Only drafts can be edited — once submitted, the chainage and layer are locked.</p>
      </div>

      <form onSubmit={handleSubmit} className="space-y-5 rounded-xl bg-white p-6 shadow-card ring-1 ring-slate-100">
        <div className="grid gap-5 sm:grid-cols-2">
          <div>
            <label className="mb-1 block text-sm font-semibold text-slate-700">Package *</label>
            <select value={packageId} onChange={(e) => setPackageId(e.target.value)} className={inputCls(errors.packageId)}>
              <option value="">Select a package</option>
              {packages.map((p) => (
                <option key={p.id} value={p.id}>{p.name || p.code || `Package ${p.id}`}</option>
              ))}
            </select>
            {errors.packageId && <p className="mt-1 text-xs font-medium text-red-600">{errors.packageId}</p>}
          </div>
          <div>
            <label className="mb-1 block text-sm font-semibold text-slate-700">Layer *</label>
            <select value={layerId} onChange={(e) => setLayerId(e.target.value)} className={inputCls(false)}>
              <option value="">Select a layer</option>
              {layers.map((l) => (
                <option key={l.id} value={l.id}>{l.name}</option>
              ))}
            </select>
          </div>
        </div>
        <div className="grid gap-5 sm:grid-cols-2">
          <div>
            <label className="mb-1 block text-sm font-semibold text-slate-700">Start chainage *</label>
            <input value={startText} onChange={(e) => setStartText(e.target.value)} placeholder="e.g. 12+300" className={`${inputCls(errors.startChainage)} font-mono`} />
            {errors.startChainage && <p className="mt-1 text-xs font-medium text-red-600">{errors.startChainage}</p>}
          </div>
          <div>
            <label className="mb-1 block text-sm font-semibold text-slate-700">End chainage *</label>
            <input value={endText} onChange={(e) => setEndText(e.target.value)} placeholder="e.g. 12+500" className={`${inputCls(errors.endChainage)} font-mono`} />
            {errors.endChainage && <p className="mt-1 text-xs font-medium text-red-600">{errors.endChainage}</p>}
          </div>
        </div>
        {rangeError && <p className="text-sm font-medium text-red-600">{rangeError}</p>}
        {length && (
          <div className="rounded-lg border border-teal-200 bg-teal-50 px-4 py-3 text-sm text-teal-800">
            Stretch: <span className="font-mono font-semibold">{formatChainage(startParsed.value)} – {formatChainage(endParsed.value)}</span>
            {' '}· Length <span className="font-semibold">{length} km</span>
          </div>
        )}
        <div>
          <label className="mb-1 block text-sm font-semibold text-slate-700">Description of work *</label>
          <textarea value={description} onChange={(e) => setDescription(e.target.value)} rows={4} className={`${inputCls(errors.description)} resize-y`} />
          {errors.description && <p className="mt-1 text-xs font-medium text-red-600">{errors.description}</p>}
        </div>
        <div className="flex flex-wrap justify-end gap-3 border-t border-slate-100 pt-5">
          <button type="button" onClick={() => navigate(`/rfis/${id}`)} className="rounded-lg border border-slate-300 px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50">
            Cancel
          </button>
          <button type="submit" disabled={submitting} className="rounded-lg bg-teal-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-teal-700 disabled:opacity-60">
            {submitting ? 'Saving…' : 'Save changes'}
          </button>
        </div>
      </form>
    </div>
  );
}
