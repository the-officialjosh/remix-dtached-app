import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import { render } from '@testing-library/react';
import {
  ONLINE_THRESHOLD_MS,
  isOnline,
  parseServerTimestamp,
  renderPresence,
} from '@/components/admin/people/presence';

// Fix "now" so relative-time checks are deterministic regardless of when
// CI runs. 2026-04-23T12:00:00Z sits after the project's "today" per CLAUDE.md.
const FIXED_NOW = new Date('2026-04-23T12:00:00Z').getTime();

beforeEach(() => {
  vi.useFakeTimers();
  vi.setSystemTime(FIXED_NOW);
});

afterEach(() => {
  vi.useRealTimers();
});

// Identity translator — assertions stay decoupled from copy.
const t = (k: string): string => k;

describe('parseServerTimestamp', () => {
  it('parses a valid ISO timestamp with explicit Z suffix', () => {
    const result = parseServerTimestamp('2026-04-23T11:59:00Z');
    expect(result).toBe(new Date('2026-04-23T11:59:00Z').getTime());
  });

  it('appends Z to ISO strings without a timezone and treats them as UTC', () => {
    // "2026-04-23T11:00:00" (no zone) should be parsed as UTC, not local.
    const zoneless = parseServerTimestamp('2026-04-23T11:00:00');
    const explicit = parseServerTimestamp('2026-04-23T11:00:00Z');
    expect(zoneless).toBe(explicit);
  });

  it('preserves an explicit negative timezone offset without re-appending Z', () => {
    // Offset of -05:00 must be honoured rather than being turned into UTC.
    const withOffset = parseServerTimestamp('2026-04-23T07:00:00-05:00');
    const equivalent = parseServerTimestamp('2026-04-23T12:00:00Z');
    expect(withOffset).toBe(equivalent);
  });

  it('returns null for an invalid timestamp string', () => {
    expect(parseServerTimestamp('not-a-date')).toBeNull();
  });

  it('returns null for null input', () => {
    expect(parseServerTimestamp(null)).toBeNull();
  });

  it('returns null for undefined input', () => {
    expect(parseServerTimestamp(undefined)).toBeNull();
  });

  it('returns null for an empty string (falsy guard)', () => {
    expect(parseServerTimestamp('')).toBeNull();
  });
});

describe('isOnline', () => {
  it('returns true when the timestamp is within the online threshold', () => {
    const oneMinuteAgo = new Date(FIXED_NOW - 60_000).toISOString();
    expect(isOnline(oneMinuteAgo)).toBe(true);
  });

  it('returns true at the edge just inside the threshold', () => {
    const justInside = new Date(FIXED_NOW - (ONLINE_THRESHOLD_MS - 1)).toISOString();
    expect(isOnline(justInside)).toBe(true);
  });

  it('returns false when the timestamp is exactly at the threshold boundary', () => {
    const atThreshold = new Date(FIXED_NOW - ONLINE_THRESHOLD_MS).toISOString();
    // Condition is `< threshold`, so the boundary itself is "not online".
    expect(isOnline(atThreshold)).toBe(false);
  });

  it('returns false when the timestamp is older than the online threshold', () => {
    const longAgo = new Date(FIXED_NOW - 10 * 60 * 1000).toISOString();
    expect(isOnline(longAgo)).toBe(false);
  });

  it('returns false for null', () => {
    expect(isOnline(null)).toBe(false);
  });

  it('returns false for undefined', () => {
    expect(isOnline(undefined)).toBe(false);
  });

  it('returns false for an unparseable timestamp', () => {
    expect(isOnline('garbage')).toBe(false);
  });
});

describe('renderPresence', () => {
  it('renders "never_active" label when lastActiveAt is null', () => {
    const { container } = render(renderPresence(null, t));
    expect(container.textContent).toContain('admin.people.never_active');
  });

  it('renders "never_active" label when lastActiveAt is undefined', () => {
    const { container } = render(renderPresence(undefined, t));
    expect(container.textContent).toContain('admin.people.never_active');
  });

  it('renders the green "online" label when within threshold', () => {
    const oneMinuteAgo = new Date(FIXED_NOW - 60_000).toISOString();
    const { container } = render(renderPresence(oneMinuteAgo, t));
    expect(container.textContent).toContain('admin.people.online');
    // Green dot class should be present on an inner span.
    expect(container.querySelector('.bg-green-400')).not.toBeNull();
  });

  it('renders a relative time string (not the online label) when away', () => {
    const tenMinutesAgo = new Date(FIXED_NOW - 10 * 60 * 1000).toISOString();
    const { container } = render(renderPresence(tenMinutesAgo, t));
    expect(container.textContent).toContain('10m ago');
    expect(container.textContent).not.toContain('admin.people.online');
    expect(container.textContent).not.toContain('admin.people.never_active');
  });
});
