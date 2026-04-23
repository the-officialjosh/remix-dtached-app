import { describe, it, expect, beforeEach } from 'vitest';
import {
  readSegmentFromUrl,
  writeSegmentToUrl,
} from '@/components/admin/people/urlSegment';

beforeEach(() => {
  // Reset URL between tests so reads don't leak across assertions.
  window.history.replaceState({}, '', '/');
});

describe('readSegmentFromUrl', () => {
  it('returns "all" when the segment param is absent', () => {
    window.history.replaceState({}, '', '?tab=people');
    expect(readSegmentFromUrl()).toBe('all');
  });

  it('returns the segment when it is one of the known values', () => {
    window.history.replaceState({}, '', '?tab=people&segment=players');
    expect(readSegmentFromUrl()).toBe('players');
  });

  it('returns "all" when the segment value is unknown', () => {
    window.history.replaceState({}, '', '?tab=people&segment=ghosts');
    expect(readSegmentFromUrl()).toBe('all');
  });

  it('accepts every known segment value', () => {
    const segments = ['all', 'players', 'coaches', 'staff', 'admins'] as const;
    for (const seg of segments) {
      window.history.replaceState({}, '', `?tab=people&segment=${seg}`);
      expect(readSegmentFromUrl()).toBe(seg);
    }
  });

  it('returns "all" when the entire query string is empty', () => {
    window.history.replaceState({}, '', '/');
    expect(readSegmentFromUrl()).toBe('all');
  });
});

describe('writeSegmentToUrl', () => {
  it('writes the segment param to the URL via history.replaceState', () => {
    writeSegmentToUrl('players');
    const params = new URLSearchParams(window.location.search);
    expect(params.get('segment')).toBe('players');
  });

  it('overwrites an existing segment param', () => {
    window.history.replaceState({}, '', '?tab=people&segment=all');
    writeSegmentToUrl('coaches');
    const params = new URLSearchParams(window.location.search);
    expect(params.get('segment')).toBe('coaches');
  });

  it('preserves other query params already present on the URL', () => {
    window.history.replaceState({}, '', '?tab=people&filter=active');
    writeSegmentToUrl('staff');
    const params = new URLSearchParams(window.location.search);
    expect(params.get('tab')).toBe('people');
    expect(params.get('filter')).toBe('active');
    expect(params.get('segment')).toBe('staff');
  });

  it('round-trips through readSegmentFromUrl', () => {
    writeSegmentToUrl('admins');
    expect(readSegmentFromUrl()).toBe('admins');
  });
});
