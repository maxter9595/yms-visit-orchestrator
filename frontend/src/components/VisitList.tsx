'use client';

import { useState } from 'react';
import type { Visit, VisitStatus } from '@/lib/types';
import { ALL_STATUSES } from '@/lib/types';
import { StatusBadge } from './StatusBadge';

export function VisitList({ visits }: { visits: Visit[] }) {
  const [filter, setFilter] = useState<VisitStatus | 'ALL'>('ALL');
  const filtered = filter === 'ALL' ? visits : visits.filter((v) => v.status === filter);

  return (
    <div className="flex h-full flex-col rounded-xl border border-slate-200 bg-white shadow-sm">
      <div className="flex items-center justify-between gap-2 border-b border-slate-100 p-3">
        <h2 className="text-sm font-semibold text-slate-700">
          Визиты <span className="text-slate-400">({filtered.length})</span>
        </h2>
        <select
          value={filter}
          onChange={(e) => setFilter(e.target.value as VisitStatus | 'ALL')}
          className="rounded border border-slate-300 bg-white px-2 py-1 text-xs text-slate-700"
        >
          <option value="ALL">Все статусы</option>
          {ALL_STATUSES.map((s) => (
            <option key={s} value={s}>
              {s}
            </option>
          ))}
        </select>
      </div>

      <ul className="max-h-[460px] flex-1 divide-y divide-slate-100 overflow-y-auto">
        {filtered.length === 0 && <li className="p-4 text-sm text-slate-400">Нет визитов</li>}
        {filtered.map((v) => (
          <li key={v.id} className="flex items-center justify-between gap-2 px-3 py-2">
            <div className="min-w-0">
              <div className="truncate text-sm font-medium text-slate-800">{v.vehicleId}</div>
              <div className="truncate text-xs text-slate-500">
                {v.driverName ?? '—'}
                {v.dockId != null ? ` · Док ${v.dockId}` : ''}
              </div>
            </div>
            <StatusBadge status={v.status} />
          </li>
        ))}
      </ul>
    </div>
  );
}
