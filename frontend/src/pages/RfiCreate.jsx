import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import toast from 'react-hot-toast';
import { ArrowLeft, Info } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useLayers } from '../hooks/useLayers';
import { rfiApi, packageApi, showError } from '../services/api';
import { parseChainage, validateChainageRange, formatChainage, lengthKm } from '../utils/chainage';
import { Spinner } from '../components/ui';

export default function RfiCreate() {
  const { role } = useAuth();
  const { layers } = useLayers();
  const navigate = useNavigate();
  const [packages, setPackages] = useState([]);
  const [loadingPkgs, setLoadingPkgs] = useState(true);
  const [submitting, setSubmitting] = useState(false);

  const [packageId, setPackageId] = useState('');
  const [layerId, setLayerId] = useState('');
  const [startText, setStartText] = useState('');
  const [endText, setEndText] = useState('');
  const [description, setDescription] = useState('');
  const [errors, setErrors] = useState({});

  useEffect(() => {
    packageApi
      .list()
      .then((list) => setPackages(list.filter((p) => p.active !== false && p.status !== 'INACTIVE')))
      .catch((err) => showError(err, 'Could not load packages'))
      .finally(() => setLoadingPkgs(false));
  }, []);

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
    if (!layerId) nextErrors.layerId = 'Select a layer';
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
      const created = await rfiApi.create({
        packageId: Number(packageId),
        layerId: Number(layerId),
        // Backend takes chainage as "km+m" strings and parses them itself.
        startChainage: startText.trim(),
        endChainage: endText.trim(),
        description: description.trim(),
      });
      toast.success(`RFI ${created?.rfiNumber || created?.number || ''} created as draft`.trim());
      navigate(`/rfis/${created.id}`);
    } catch (err) {
      // Backend chainage errors (e.g. "GSB not approved on 10+500 to 10+700") shown verbatim.
      showError(err, 'Could not create RFI');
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

  return (
    <div className="mx-auto max-w-3xl space-y-5">
      <div>
        <button
          onClick={() => navigate('/rfis')}
          className="mb-3 inline-flex items-center gap-1.5 text-sm font-semibold text-slate-500 hover:text-navy"
        >
          <ArrowLeft size={15} /> Back to RFIs
        </button>
        <h1 className="text-2xl font-extrabold tracking-tight text-navy">Raise a new RFI</h1>
        <p className="mt-1 text-sm text-slate-500">
          Request inspection for a completed stretch of a pavement layer. Chainage is checked
          against the layer sequence — the previous layer must be approved on that stretch first.
        </p>
      </div>

      {loadingPkgs ? (
        <Spinner label="Loading packages…" />
      ) : (
        <form onSubmit={handleSubmit} className="space-y-5 rounded-xl bg-white p-6 shadow-card ring-1 ring-slate-100">
          <div className="grid gap-5 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-sm font-semibold text-slate-700">Package *</label>
              <select value={packageId} onChange={(e) => setPackageId(e.target.value)} className={inputCls(errors.packageId)}>
                <option value="">Select a package</option>
                {packages.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.name || p.code || `Package ${p.id}`}
                    {p.totalLengthKm ? ` · ${p.totalLengthKm} km` : ''}
                  </option>
                ))}
              </select>
              {errors.packageId && <p className="mt-1 text-xs font-medium text-red-600">{errors.packageId}</p>}
              {packages.length === 0 && (
                <p className="mt-1 text-xs text-amber-600">No active packages available — ask an admin to create one.</p>
              )}
            </div>
            <div>
              <label className="mb-1 block text-sm font-semibold text-slate-700">Layer *</label>
              <select value={layerId} onChange={(e) => setLayerId(e.target.value)} className={inputCls(errors.layerId)}>
                <option value="">Select a layer</option>
                {layers.map((l) => (
                  <option key={l.id} value={l.id}>{l.name}</option>
                ))}
              </select>
              {errors.layerId && <p className="mt-1 text-xs font-medium text-red-600">{errors.layerId}</p>}
              <p className="mt-1 text-xs text-slate-400">Layers must be completed in order: Embankment → Subgrade → GSB → WMM → DBM → BC.</p>
            </div>
          </div>

          <div className="grid gap-5 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-sm font-semibold text-slate-700">Start chainage *</label>
              <input
                value={startText}
                onChange={(e) => setStartText(e.target.value)}
                placeholder="e.g. 12+300"
                className={`${inputCls(errors.startChainage)} font-mono`}
              />
              {errors.startChainage ? (
                <p className="mt-1 text-xs font-medium text-red-600">{errors.startChainage}</p>
              ) : (
                <p className="mt-1 text-xs text-slate-400">
                  {startParsed.value != null ? `= ${startParsed.value.toLocaleString('en-IN')} m` : 'Format: km+m, e.g. 12+300'}
                </p>
              )}
            </div>
            <div>
              <label className="mb-1 block text-sm font-semibold text-slate-700">End chainage *</label>
              <input
                value={endText}
                onChange={(e) => setEndText(e.target.value)}
                placeholder="e.g. 12+500"
                className={`${inputCls(errors.endChainage)} font-mono`}
              />
              {errors.endChainage ? (
                <p className="mt-1 text-xs font-medium text-red-600">{errors.endChainage}</p>
              ) : (
                <p className="mt-1 text-xs text-slate-400">
                  {endParsed.value != null ? `= ${endParsed.value.toLocaleString('en-IN')} m` : 'Format: km+m, e.g. 12+500'}
                </p>
              )}
            </div>
          </div>

          {rangeError && (
            <div className="flex items-start gap-2 rounded-lg border border-red-200 bg-red-50 px-3.5 py-3 text-sm text-red-700">
              <Info size={16} className="mt-0.5 shrink-0" />
              {rangeError}
            </div>
          )}

          {length && (
            <div className="rounded-lg border border-teal-200 bg-teal-50 px-4 py-3 text-sm text-teal-800">
              Stretch: <span className="font-mono font-semibold">{formatChainage(startParsed.value)} – {formatChainage(endParsed.value)}</span>
              {' '}· Length <span className="font-semibold">{length} km</span>
            </div>
          )}

          <div>
            <label className="mb-1 block text-sm font-semibold text-slate-700">Description of work *</label>
            <textarea
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              rows={4}
              placeholder="e.g. GSB layer completed and compacted, ready for inspection with test results attached."
              className={`${inputCls(errors.description)} resize-y`}
            />
            {errors.description && <p className="mt-1 text-xs font-medium text-red-600">{errors.description}</p>}
          </div>

          <div className="flex flex-wrap justify-end gap-3 border-t border-slate-100 pt-5">
            <button
              type="button"
              onClick={() => navigate('/rfis')}
              className="rounded-lg border border-slate-300 px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="rounded-lg bg-teal-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-teal-700 disabled:opacity-60"
            >
              {submitting ? 'Creating…' : 'Create RFI (Draft)'}
            </button>
          </div>
          <p className="text-xs text-slate-400">
            The RFI is saved as a draft first — submit it from the detail page once you&apos;re happy with it.
            {role === 'CONTRACTOR' ? '' : ' You are raising this on behalf of the project.'}
          </p>
        </form>
      )}
    </div>
  );
}
