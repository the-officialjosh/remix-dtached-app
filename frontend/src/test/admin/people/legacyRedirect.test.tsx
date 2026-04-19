import { describe, it, expect, beforeEach } from 'vitest';
import { resolveAdminTabFromUrl } from '@/lib/adminTabRedirect';

beforeEach(() => {
  window.history.replaceState({}, '', '/');
});

describe('resolveAdminTabFromUrl', () => {
  it('rewrites ?tab=users to ?tab=people&segment=all', () => {
    window.history.replaceState({}, '', '?tab=users');
    expect(resolveAdminTabFromUrl()).toBe('people');
    const params = new URLSearchParams(window.location.search);
    expect(params.get('tab')).toBe('people');
    expect(params.get('segment')).toBe('all');
  });

  it('rewrites ?tab=players to ?tab=people&segment=players', () => {
    window.history.replaceState({}, '', '?tab=players');
    expect(resolveAdminTabFromUrl()).toBe('people');
    const params = new URLSearchParams(window.location.search);
    expect(params.get('tab')).toBe('people');
    expect(params.get('segment')).toBe('players');
  });

  it('preserves an explicit segment when redirecting', () => {
    window.history.replaceState({}, '', '?tab=users&segment=admins');
    resolveAdminTabFromUrl();
    const params = new URLSearchParams(window.location.search);
    expect(params.get('tab')).toBe('people');
    expect(params.get('segment')).toBe('admins');
  });

  it('leaves other tabs unchanged', () => {
    window.history.replaceState({}, '', '?tab=teams');
    expect(resolveAdminTabFromUrl()).toBe('teams');
    const params = new URLSearchParams(window.location.search);
    expect(params.get('tab')).toBe('teams');
    expect(params.get('segment')).toBeNull();
  });

  it('defaults to overview for unknown tabs', () => {
    window.history.replaceState({}, '', '?tab=bogus');
    expect(resolveAdminTabFromUrl()).toBe('overview');
  });
});
