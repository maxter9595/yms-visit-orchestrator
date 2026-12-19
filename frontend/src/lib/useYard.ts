'use client';

import { useEffect, useState } from 'react';
import type { YardConfig } from './types';

/** Fetches the genplan geometry from GET /api/yard (public). */
export function useYard() {
  const [yard, setYard] = useState<YardConfig | null>(null);

  useEffect(() => {
    let cancelled = false;
    fetch('/api/yard')
      .then((r) => {
        if (!r.ok) throw new Error(`HTTP ${r.status}`);
        return r.json() as Promise<YardConfig>;
      })
      .then((data) => {
        if (!cancelled) setYard(data);
      })
      .catch(() => {
        /* fallback geometry is used while yard is null */
      });
    return () => {
      cancelled = true;
    };
  }, []);

  return { yard };
}
