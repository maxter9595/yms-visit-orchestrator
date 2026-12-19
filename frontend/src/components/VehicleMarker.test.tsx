import { render, screen } from '@testing-library/react';
import { describe, it, expect } from 'vitest';
import { VehicleMarker } from './VehicleMarker';
import type { Visit } from '../lib/types';

const visit: Visit = {
  id: 1,
  vehicleId: 'TRUCK-7',
  driverName: 'Ivan',
  status: 'AT_DOCK',
  slotId: 1,
  dockId: 2,
  createdAt: '2026-01-01T00:00:00Z',
  updatedAt: '2026-01-01T00:00:00Z',
};

describe('VehicleMarker', () => {
  it('renders vehicle id and dock label at the given position', () => {
    render(
      <svg>
        <VehicleMarker visit={visit} pos={{ x: 350, y: 70 }} />
      </svg>,
    );
    expect(screen.getByText('TRUCK-7')).toBeTruthy();
    expect(screen.getByText('AT_DOCK · Док 2')).toBeTruthy();
  });
});
