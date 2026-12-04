import { parseChainage, formatChainage } from './chainage';

/**
 * Normalise backend DTO shapes so pages don't depend on one field spelling.
 * Real backend DTOs (verified against ../backend source):
 * - UserDto: {id, email, fullName, role, company, active}
 * - RfiDto: {id, rfiNumber, packageId, packageCode, layerId, layerCode, layerName,
 *   revision, status, startChainage ("12+300"), endChainage, startChainageM,
 *   endChainageM, lengthKm, description, createdByName, assignedEngineerName,
 *   remarks, submittedAt, scheduledAt, inspectedAt, decidedAt, createdAt}
 * - PackageDto: {id, code, name, startChainage, endChainage, startChainageM,
 *   endChainageM, active, totalKm}
 * - SegmentDto: {startChainage, endChainage, startChainageM, endChainageM,
 *   lengthKm, status: APPROVED | REJECTED | OPEN}
 */

export function displayName(user) {
  if (!user) return '—';
  return user.fullName || user.name || user.email || '—';
}

export function rfiLayer(r) {
  if (!r) return '—';
  return r.layerName || r.layerCode || r.layer || '—';
}

export function rfiPackage(r) {
  if (!r) return '—';
  return r.packageName || r.packageCode || r.package?.name || r.package?.code || (r.packageId ? `Package ${r.packageId}` : '—');
}

/** Chainage in metres from an RFI/package/segment DTO. */
export function dtoStartM(d) {
  if (d == null) return null;
  if (d.startChainageM != null) return Number(d.startChainageM);
  if (typeof d.startChainage === 'string') {
    const p = parseChainage(d.startChainage);
    return p.error ? null : p.value;
  }
  if (d.startM != null) return Number(d.startM);
  return null;
}

export function dtoEndM(d) {
  if (d == null) return null;
  if (d.endChainageM != null) return Number(d.endChainageM);
  if (typeof d.endChainage === 'string') {
    const p = parseChainage(d.endChainage);
    return p.error ? null : p.value;
  }
  if (d.endM != null) return Number(d.endM);
  return null;
}

/** Display chainage string ("12+300") for a DTO, falling back to metres. */
export function dtoChainage(d) {
  if (d == null) return '—';
  if (typeof d.startChainage === 'string' && d.startChainage) return d.startChainage;
  const s = dtoStartM(d);
  return s == null ? '—' : formatChainage(s);
}

export function dtoChainageRange(d) {
  if (d == null) return '—';
  const start = dtoChainage(d);
  let end = '—';
  if (typeof d.endChainage === 'string' && d.endChainage) end = d.endChainage;
  else {
    const e = dtoEndM(d);
    end = e == null ? '—' : formatChainage(e);
  }
  return `${start} – ${end}`;
}

/** Length in km (2 decimals) from a DTO, or null. */
export function dtoLengthKm(d) {
  if (d == null) return null;
  if (d.lengthKm != null) return Number(d.lengthKm).toFixed(2);
  const s = dtoStartM(d);
  const e = dtoEndM(d);
  if (s == null || e == null) return null;
  return ((e - s) / 1000).toFixed(2);
}
