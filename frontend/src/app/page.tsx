'use client';

import { YardMap } from '@/components/YardMap';
import { VisitList } from '@/components/VisitList';
import { useVisits } from '@/lib/useVisits';
import { useYard } from '@/lib/useYard';
import { DEFAULT_YARD } from '@/lib/yard';

export default function Home() {
  const { visits, error } = useVisits();
  const { yard } = useYard();

  return (
    <main className="min-h-screen bg-slate-100 p-4 md:p-6">
      <header className="mb-4">
        <h1 className="text-2xl font-bold text-slate-800">YMS Visit Orchestrator — генплан РЦ</h1>
        <p className="text-sm text-slate-500">
          Живая схема: въезд → шлагбаум → двор → доки → выезд · real-time (SSE)
        </p>
      </header>

      {error && (
        <p className="mb-4 rounded-lg bg-red-100 p-3 text-sm text-red-700">Ошибка загрузки: {error}</p>
      )}

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
        <section className="lg:col-span-2">
          <YardMap yard={yard ?? DEFAULT_YARD} visits={visits} />
        </section>
        <section>
          <VisitList visits={visits} />
        </section>
      </div>
    </main>
  );
}
