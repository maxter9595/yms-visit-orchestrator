import type { Visit, YardConfig } from '@/lib/types';
import { positionForVisit } from '@/lib/yard';
import { VehicleMarker } from './VehicleMarker';

/**
 * SVG-генплан, нарисованный по конфигурации с бэкенда (GET /api/yard):
 * шлагбаумы, двор и доки берут координаты из {@link YardConfig}.
 */
export function YardMap({ yard, visits }: { yard: YardConfig; visits: Visit[] }) {
  const roadY = yard.gateEntry.y - 10;

  // Разводим ТС, попавшие в одну точку (например, очередь), на 20px по вертикали.
  const seen = new Map<string, number>();
  const positioned = visits.map((visit) => {
    const base = positionForVisit(visit.status, visit.dockId, yard);
    const key = `${base.x},${base.y}`;
    const n = seen.get(key) ?? 0;
    seen.set(key, n + 1);
    return { visit, pos: { x: base.x, y: base.y + n * 20 } };
  });

  return (
    <div className="rounded-xl border border-slate-200 bg-white p-3 shadow-sm">
      <svg
        viewBox="0 0 900 440"
        className="h-auto w-full"
        role="img"
        aria-label="Генплан распределительного центра"
      >
        {/* Дорога въезда + шлагбаум */}
        <rect x="0" y={roadY} width={yard.gateEntry.x - 20} height="20" fill="#cbd5e1" />
        <rect x={yard.gateEntry.x - 17} y={yard.gateEntry.y - 32} width="34" height="64" rx="5" fill="#475569" />
        <text x={yard.gateEntry.x} y={yard.gateEntry.y + 50} textAnchor="middle" fontSize="11" fill="#475569">
          Шлагбаум въезда
        </text>

        {/* Двор · зона ожидания */}
        <rect
          x={yard.yardZone.x}
          y={yard.yardZone.y}
          width={yard.yardZone.width}
          height={yard.yardZone.height}
          rx="12"
          fill="#e2e8f0"
          stroke="#94a3b8"
          strokeDasharray="6 4"
        />
        <text
          x={yard.yardZone.x + yard.yardZone.width / 2}
          y={yard.yardZone.y + yard.yardZone.height - 10}
          textAnchor="middle"
          fontSize="12"
          fill="#64748b"
        >
          Двор · зона ожидания
        </text>

        {/* Доки */}
        {yard.docks.map((dock) => (
          <g key={dock.id}>
            <rect x={dock.x - 35} y={dock.y - 20} width="70" height="40" rx="4" fill="#f8fafc" stroke="#64748b" />
            <text x={dock.x} y={dock.y + 4} textAnchor="middle" fontSize="12" fill="#334155">
              {dock.name}
            </text>
            <line x1={dock.x} y1={dock.y + 20} x2={dock.x} y2={yard.yardZone.y} stroke="#94a3b8" strokeDasharray="3 3" />
          </g>
        ))}

        {/* Шлагбаум выезда + дорога */}
        <rect x={yard.gateExit.x - 17} y={yard.gateExit.y - 32} width="34" height="64" rx="5" fill="#475569" />
        <text x={yard.gateExit.x} y={yard.gateExit.y + 50} textAnchor="middle" fontSize="11" fill="#475569">
          Шлагбаум выезда
        </text>
        <rect x={yard.gateExit.x + 17} y={roadY} width={900 - yard.gateExit.x - 17} height="20" fill="#cbd5e1" />

        {/* Подписи */}
        <text x="30" y={roadY - 14} fontSize="13" fontWeight="600" fill="#334155">
          Въезд
        </text>
        <text x="880" y={roadY - 14} fontSize="13" fontWeight="600" fill="#334155" textAnchor="end">
          Выезд
        </text>

        {/* Транспортные средства */}
        {positioned.map(({ visit, pos }) => (
          <VehicleMarker key={visit.id} visit={visit} pos={pos} />
        ))}
      </svg>
    </div>
  );
}
