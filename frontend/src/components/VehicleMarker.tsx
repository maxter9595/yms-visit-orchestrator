import type { Point, Visit } from '@/lib/types';

/**
 * Иконка ТС на генплане. Позиция передаётся явно (вычисляется в YardMap из
 * статуса + конфигурации /api/yard); CSS-transition анимирует перемещение.
 */
export function VehicleMarker({ visit, pos }: { visit: Visit; pos: Point }) {
  const label = `${visit.status}${visit.dockId != null ? ` · Док ${visit.dockId}` : ''}`;

  return (
    <g
      style={{
        transform: `translate(${pos.x}px, ${pos.y}px)`,
        transition: 'transform 0.7s ease-in-out',
      }}
    >
      <text textAnchor="middle" dominantBaseline="central" fontSize="24">
        🚚
      </text>
      <text textAnchor="middle" y="20" fontSize="10" fontWeight="600" fill="#334155">
        {visit.vehicleId}
      </text>
      <text textAnchor="middle" y="32" fontSize="9" fill="#64748b">
        {label}
      </text>
    </g>
  );
}
