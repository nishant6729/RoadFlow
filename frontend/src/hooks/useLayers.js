import { useEffect, useState } from 'react';
import { getLayersCached } from '../services/api';

/** Fallback layer order (used only if GET /api/layers fails). */
export const FALLBACK_LAYERS = [
  { id: 1, name: 'Embankment', code: 'EMB', orderIndex: 1 },
  { id: 2, name: 'Subgrade', code: 'SUB', orderIndex: 2 },
  { id: 3, name: 'GSB', code: 'GSB', orderIndex: 3 },
  { id: 4, name: 'WMM', code: 'WMM', orderIndex: 4 },
  { id: 5, name: 'DBM', code: 'DBM', orderIndex: 5 },
  { id: 6, name: 'BC', code: 'BC', orderIndex: 6 },
];

export function useLayers() {
  const [layers, setLayers] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    getLayersCached()
      .then((list) => {
        if (!cancelled) setLayers(list.length ? list : FALLBACK_LAYERS);
      })
      .catch(() => {
        if (!cancelled) setLayers(FALLBACK_LAYERS);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  return { layers, loading };
}

export function layerIdByName(layers, name) {
  const found = layers.find(
    (l) => l.name === name || l.code === name || String(l.name).toUpperCase() === String(name).toUpperCase(),
  );
  return found ? found.id : null;
}
