/**
 * Chainage helpers. Backend stores chainage as integer metres.
 * Display format is "12+300" (km + metres).
 */

/** Format integer metres as "12+300". */
export function formatChainage(metres) {
  if (metres === null || metres === undefined || metres === '' || Number.isNaN(Number(metres))) return '—';
  const m = Math.round(Number(metres));
  const km = Math.floor(m / 1000);
  const rem = m % 1000;
  return `${km}+${String(rem).padStart(3, '0')}`;
}

/** Format a range: "10+500 – 10+700". */
export function formatChainageRange(startM, endM) {
  return `${formatChainage(startM)} – ${formatChainage(endM)}`;
}

/** Length in km with 2 decimals, e.g. 0.20 km. */
export function lengthKm(startM, endM) {
  if (startM === null || startM === undefined || endM === null || endM === undefined) return null;
  return ((Number(endM) - Number(startM)) / 1000).toFixed(2);
}

/**
 * Parse a chainage input into integer metres.
 * Accepts: "12+300", "12+30", "12300" (plain metres), "12.3" (km, decimal),
 * "12.300 km", "12+300 m". Returns { value } or { error }.
 */
export function parseChainage(input) {
  if (input === null || input === undefined) return { error: 'Chainage is required' };
  const raw = String(input).trim().replace(/\s+/g, '');
  if (!raw) return { error: 'Chainage is required' };
  const clean = raw.replace(/m$/i, '').replace(/km$/i, '');

  // "12+300" form
  if (clean.includes('+')) {
    const parts = clean.split('+');
    if (parts.length !== 2) return { error: `Invalid chainage "${input}" — use km+m, e.g. 12+300` };
    const [kmPart, mPart] = parts;
    if (!/^\d+$/.test(kmPart) || !/^\d{1,3}$/.test(mPart)) {
      return { error: `Invalid chainage "${input}" — use km+m, e.g. 12+300` };
    }
    return { value: Number(kmPart) * 1000 + Number(mPart) };
  }

  // Plain integer metres, e.g. "12300"
  if (/^\d+$/.test(clean)) return { value: Number(clean) };

  // Decimal kilometres, e.g. "12.3"
  if (/^\d+\.\d+$/.test(clean)) return { value: Math.round(Number(clean) * 1000) };

  return { error: `Invalid chainage "${input}" — use km+m, e.g. 12+300` };
}

/** Validate a from/to pair. Returns an error string or null. */
export function validateChainageRange(startInput, endInput) {
  const s = parseChainage(startInput);
  if (s.error) return s.error;
  const e = parseChainage(endInput);
  if (e.error) return e.error;
  if (e.value <= s.value) return 'End chainage must be greater than start chainage';
  return null;
}
