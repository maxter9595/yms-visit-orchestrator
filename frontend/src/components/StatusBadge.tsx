import type { VisitStatus } from '@/lib/types';

const STATUS_META: Record<VisitStatus, { label: string; className: string }> = {
  CREATED: { label: 'Предзапись', className: 'bg-slate-400 text-white' },
  SCHEDULED: { label: 'Запланирован', className: 'bg-blue-500 text-white' },
  QUEUED: { label: 'В очереди', className: 'bg-amber-500 text-white' },
  AT_GATE: { label: 'На шлагбауме', className: 'bg-yellow-500 text-black' },
  IN_YARD: { label: 'Во дворе', className: 'bg-cyan-600 text-white' },
  AT_DOCK: { label: 'На доке', className: 'bg-indigo-500 text-white' },
  LOADING: { label: 'Погрузка', className: 'bg-purple-500 text-white' },
  DEPARTED: { label: 'Уехал', className: 'bg-green-500 text-white' },
  REJECTED: { label: 'Отклонён', className: 'bg-red-500 text-white' },
  EXPIRED: { label: 'Истёк', className: 'bg-stone-500 text-white' },
};

export function StatusBadge({ status }: { status: VisitStatus }) {
  const meta = STATUS_META[status] ?? STATUS_META.CREATED;
  return (
    <span className={`inline-block shrink-0 rounded-full px-2 py-0.5 text-xs font-medium ${meta.className}`}>
      {meta.label}
    </span>
  );
}
