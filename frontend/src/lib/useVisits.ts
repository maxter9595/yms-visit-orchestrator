'use client';

import { useEffect, useState } from 'react';
import type { Visit } from './types';
import { login } from './auth';

const POLL_INTERVAL_MS = 3000;

/**
 * Real-time visit list: authenticates, loads the initial list, then subscribes
 * to SSE (GET /api/visits/stream). Falls back to polling when EventSource is
 * unavailable.
 */
export function useVisits() {
  const [visits, setVisits] = useState<Visit[]>([]);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    let token: string | null = null;

    async function load() {
      try {
        if (!token) token = await login();
        const res = await fetch('/api/visits', {
          headers: { Authorization: `Bearer ${token}` },
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const data = (await res.json()) as Visit[];
        if (!cancelled) {
          setVisits(data);
          setError(null);
        }
      } catch (e) {
        if (!cancelled) setError(e instanceof Error ? e.message : String(e));
      }
    }

    void load();

    let eventSource: EventSource | null = null;
    let timer: ReturnType<typeof setInterval> | null = null;

    if (typeof EventSource !== 'undefined') {
      eventSource = new EventSource('/api/visits/stream');
      eventSource.addEventListener('visit-status', () => {
        void load();
      });
    } else {
      timer = setInterval(() => {
        void load();
      }, POLL_INTERVAL_MS);
    }

    return () => {
      cancelled = true;
      eventSource?.close();
      if (timer) clearInterval(timer);
    };
  }, []);

  return { visits, error };
}
