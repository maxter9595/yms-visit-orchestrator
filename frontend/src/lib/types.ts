export type VisitStatus =
  | 'CREATED'
  | 'SCHEDULED'
  | 'QUEUED'
  | 'AT_GATE'
  | 'IN_YARD'
  | 'AT_DOCK'
  | 'LOADING'
  | 'DEPARTED'
  | 'REJECTED'
  | 'EXPIRED';

export interface Visit {
  id: number;
  vehicleId: string;
  driverName: string | null;
  status: VisitStatus;
  slotId: number | null;
  dockId: number | null;
  createdAt: string;
  updatedAt: string;
}

export const ALL_STATUSES: VisitStatus[] = [
  'CREATED',
  'SCHEDULED',
  'QUEUED',
  'AT_GATE',
  'IN_YARD',
  'AT_DOCK',
  'LOADING',
  'DEPARTED',
  'REJECTED',
  'EXPIRED',
];

// Genplan configuration (served by GET /api/yard)
export interface Point {
  x: number;
  y: number;
}

export interface Rect {
  x: number;
  y: number;
  width: number;
  height: number;
}

export interface DockConfig {
  id: number;
  name: string;
  x: number;
  y: number;
}

export interface YardConfig {
  gateEntry: Point;
  gateExit: Point;
  yardZone: Rect;
  docks: DockConfig[];
}
