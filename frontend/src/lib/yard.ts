import type { Point, VisitStatus, YardConfig } from './types';

/**
 * Fallback geometry (matches the backend default in application.yml). Used only
 * while GET /api/yard is loading; the primary source is the backend config.
 */
export const DEFAULT_YARD: YardConfig = {
  gateEntry: { x: 187, y: 320 },
  gateExit: { x: 541, y: 320 },
  yardZone: { x: 204, y: 190, width: 320, height: 180 },
  docks: [
    { id: 1, name: 'Dock 1', x: 265, y: 70 },
    { id: 2, name: 'Dock 2', x: 350, y: 70 },
    { id: 3, name: 'Dock 3', x: 435, y: 70 },
    { id: 4, name: 'Dock 4', x: 520, y: 70 },
  ],
};

/** Position of a dock by its id (1..n); falls back to the first dock. */
export function dockPosition(dockId: number | null | undefined, yard: YardConfig): Point {
  const dock = yard.docks.find((d) => d.id === dockId) ?? yard.docks[0];
  return dock ? { x: dock.x, y: dock.y } : { x: 0, y: 0 };
}

/**
 * Маппинг статус визита → координаты ТС на генплане (по данным /api/yard).
 */
export function positionForVisit(
  status: VisitStatus,
  dockId: number | null | undefined,
  yard: YardConfig,
): Point {
  switch (status) {
    case 'CREATED':
      return { x: yard.gateEntry.x - 110, y: yard.gateEntry.y };
    case 'SCHEDULED':
      return { x: yard.gateEntry.x - 60, y: yard.gateEntry.y };
    case 'QUEUED':
      return { x: yard.gateEntry.x - 30, y: yard.gateEntry.y };
    case 'AT_GATE':
      return { x: yard.gateEntry.x, y: yard.gateEntry.y };
    case 'IN_YARD':
      return {
        x: yard.yardZone.x + yard.yardZone.width / 2,
        y: yard.yardZone.y + yard.yardZone.height / 2,
      };
    case 'AT_DOCK':
    case 'LOADING':
      return dockPosition(dockId, yard);
    case 'DEPARTED':
      return { x: yard.gateExit.x + 110, y: yard.gateExit.y };
    case 'REJECTED':
    case 'EXPIRED':
    default:
      return {
        x: yard.gateEntry.x - 110,
        y: yard.yardZone.y + yard.yardZone.height + 60,
      };
  }
}
