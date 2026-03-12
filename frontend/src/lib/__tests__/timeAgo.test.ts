import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { timeAgo } from '../timeAgo';

describe('timeAgo', () => {
  beforeEach(() => {
    // Fix "now" to a known timestamp: 2026-03-12T12:00:00Z
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2026-03-12T12:00:00Z'));
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  // ─── Basic formatting ───

  it('returns "Just now" for timestamps less than 1 minute ago', () => {
    const thirtySecsAgo = new Date('2026-03-12T11:59:30Z').toISOString();
    expect(timeAgo(thirtySecsAgo)).toBe('Just now');
  });

  it('returns minutes for timestamps under 1 hour ago', () => {
    const fiveMinAgo = new Date('2026-03-12T11:55:00Z').toISOString();
    expect(timeAgo(fiveMinAgo)).toBe('5m ago');
  });

  it('returns hours for timestamps under 24 hours ago', () => {
    const threeHoursAgo = new Date('2026-03-12T09:00:00Z').toISOString();
    expect(timeAgo(threeHoursAgo)).toBe('3h ago');
  });

  it('returns days for timestamps over 24 hours ago', () => {
    const twoDaysAgo = new Date('2026-03-10T12:00:00Z').toISOString();
    expect(timeAgo(twoDaysAgo)).toBe('2d ago');
  });

  // ─── Edge cases ───

  it('returns empty string for empty input', () => {
    expect(timeAgo('')).toBe('');
  });

  it('returns "Just now" for timestamps exactly now', () => {
    const now = new Date('2026-03-12T12:00:00Z').toISOString();
    expect(timeAgo(now)).toBe('Just now');
  });

  // ─── Negative timestamp fix (the whole reason this utility exists) ───

  it('clamps negative diffs to "Just now" instead of showing "-Xm ago"', () => {
    // Timestamp 5 minutes in the FUTURE (server clock ahead)
    const futureTime = new Date('2026-03-12T12:05:00Z').toISOString();
    expect(timeAgo(futureTime)).toBe('Just now');
  });

  it('clamps large negative diffs (server hours ahead)', () => {
    const wayFuture = new Date('2026-03-12T16:00:00Z').toISOString();
    expect(timeAgo(wayFuture)).toBe('Just now');
  });

  // ─── Boundary values ───

  it('returns "59m ago" at 59 minutes', () => {
    const fiftyNineMinAgo = new Date('2026-03-12T11:01:00Z').toISOString();
    expect(timeAgo(fiftyNineMinAgo)).toBe('59m ago');
  });

  it('returns "1h ago" at exactly 60 minutes', () => {
    const oneHourAgo = new Date('2026-03-12T11:00:00Z').toISOString();
    expect(timeAgo(oneHourAgo)).toBe('1h ago');
  });

  it('returns "23h ago" at 23 hours', () => {
    const twentyThreeHrs = new Date('2026-03-11T13:00:00Z').toISOString();
    expect(timeAgo(twentyThreeHrs)).toBe('23h ago');
  });

  it('returns "1d ago" at exactly 24 hours', () => {
    const oneDayAgo = new Date('2026-03-11T12:00:00Z').toISOString();
    expect(timeAgo(oneDayAgo)).toBe('1d ago');
  });
});
