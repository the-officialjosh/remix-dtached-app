import { describe, it, expect } from 'vitest';
import { eventIsCurrent, formatRole, formatStaffRole, isPresent } from '../utils';

it('preserves zero scores and prices while omitting missing values', () => {
  expect([0, null, undefined, 7].filter(isPresent)).toEqual([0, 7]);
});

describe('formatRole', () => {
  it('formats PLAYER to "Player"', () => {
    expect(formatRole('PLAYER')).toBe('Player');
  });

  it('formats TEAM_MANAGER to "Team Manager"', () => {
    expect(formatRole('TEAM_MANAGER')).toBe('Team Manager');
  });

  it('formats ADMIN to "Admin"', () => {
    expect(formatRole('ADMIN')).toBe('Admin');
  });

  it('returns "Member" for null', () => {
    expect(formatRole(null)).toBe('Member');
  });

  it('returns "Member" for undefined', () => {
    expect(formatRole(undefined)).toBe('Member');
  });

  it('formats HEAD_COACH to "Head Coach"', () => {
    expect(formatRole('HEAD_COACH')).toBe('Head Coach');
  });
});

describe('formatStaffRole', () => {
  it('uses canonical label for HEAD_COACH', () => {
    expect(formatStaffRole('HEAD_COACH')).toBe('Head Coach');
  });

  it('uses canonical label for ASSISTANT_COACH', () => {
    expect(formatStaffRole('ASSISTANT_COACH')).toBe('Coach');
  });

  it('uses canonical label for TEAM_MANAGER', () => {
    expect(formatStaffRole('TEAM_MANAGER')).toBe('Team Manager');
  });

  it('falls back to formatRole for unknown roles', () => {
    expect(formatStaffRole('STAFF')).toBe('Staff');
  });

  it('returns "Staff" for null', () => {
    expect(formatStaffRole(null)).toBe('Staff');
  });
});

describe('eventIsCurrent', () => {
  it('keeps a tournament visible through the entire final local day', () => {
    expect(eventIsCurrent('2027-07-18', new Date(2027, 6, 18, 23, 59, 59, 999))).toBe(true);
    expect(eventIsCurrent('2027-07-18', new Date(2027, 6, 19))).toBe(false);
  });
});
