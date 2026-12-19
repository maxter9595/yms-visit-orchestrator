import { describe, it, expect } from 'vitest';
import { positionForVisit, dockPosition, DEFAULT_YARD } from './yard';

const yard = DEFAULT_YARD;

describe('positionForVisit', () => {
  it('maps outside states (CREATED, REJECTED, EXPIRED)', () => {
    expect(positionForVisit('CREATED', null, yard)).toEqual({
      x: yard.gateEntry.x - 110,
      y: yard.gateEntry.y,
    });
    expect(positionForVisit('REJECTED', null, yard)).toEqual({
      x: yard.gateEntry.x - 110,
      y: yard.yardZone.y + yard.yardZone.height + 60,
    });
    expect(positionForVisit('EXPIRED', null, yard)).toEqual({
      x: yard.gateEntry.x - 110,
      y: yard.yardZone.y + yard.yardZone.height + 60,
    });
  });

  it('maps the entry path', () => {
    expect(positionForVisit('SCHEDULED', null, yard)).toEqual({ x: yard.gateEntry.x - 60, y: yard.gateEntry.y });
    expect(positionForVisit('QUEUED', null, yard)).toEqual({ x: yard.gateEntry.x - 30, y: yard.gateEntry.y });
    expect(positionForVisit('AT_GATE', null, yard)).toEqual({ x: yard.gateEntry.x, y: yard.gateEntry.y });
  });

  it('maps yard and exit', () => {
    expect(positionForVisit('IN_YARD', null, yard)).toEqual({
      x: yard.yardZone.x + yard.yardZone.width / 2,
      y: yard.yardZone.y + yard.yardZone.height / 2,
    });
    expect(positionForVisit('DEPARTED', null, yard)).toEqual({ x: yard.gateExit.x + 110, y: yard.gateExit.y });
  });

  it('maps dock states by dockId', () => {
    expect(positionForVisit('AT_DOCK', 1, yard)).toEqual({ x: yard.docks[0].x, y: yard.docks[0].y });
    expect(positionForVisit('AT_DOCK', 4, yard)).toEqual({ x: yard.docks[3].x, y: yard.docks[3].y });
    expect(positionForVisit('LOADING', 2, yard)).toEqual({ x: yard.docks[1].x, y: yard.docks[1].y });
  });

  it('falls back to the first dock for missing/out-of-range dockId', () => {
    expect(positionForVisit('AT_DOCK', null, yard)).toEqual({ x: yard.docks[0].x, y: yard.docks[0].y });
    expect(positionForVisit('AT_DOCK', 99, yard)).toEqual({ x: yard.docks[0].x, y: yard.docks[0].y });
    expect(dockPosition(undefined, yard)).toEqual({ x: yard.docks[0].x, y: yard.docks[0].y });
  });
});
