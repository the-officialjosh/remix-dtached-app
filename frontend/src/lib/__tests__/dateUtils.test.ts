import { describe, it, expect } from 'vitest';
import { addBusinessDays, estimateInHandRange } from '../dateUtils';

describe('addBusinessDays', () => {
  it('skips weekends', () => {
    expect(addBusinessDays(new Date('2026-04-24T00:00:00Z'), 1).toISOString().slice(0, 10)).toBe('2026-04-27');
  });
  it('adds ten business days over two weeks', () => {
    expect(addBusinessDays(new Date('2026-04-27T00:00:00Z'), 10).toISOString().slice(0, 10)).toBe('2026-05-11');
  });
});

describe('estimateInHandRange', () => {
  it('STANDARD = +20 to +30 business days', () => {
    const { start, end } = estimateInHandRange(new Date('2026-04-27T00:00:00Z'), 'STANDARD');
    expect(start.toISOString().slice(0, 10)).toBe('2026-05-25');
    expect(end.toISOString().slice(0, 10)).toBe('2026-06-08');
  });
  it('CUSTOM = +30 to +40 business days', () => {
    const { start, end } = estimateInHandRange(new Date('2026-04-27T00:00:00Z'), 'CUSTOM');
    expect(start.toISOString().slice(0, 10)).toBe('2026-06-08');
    expect(end.toISOString().slice(0, 10)).toBe('2026-06-22');
  });
});
