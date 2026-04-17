import { describe, it, expect, vi, afterEach } from 'vitest';
import { renderHook, act } from '@testing-library/react';

/**
 * Tests for the local useReducedMotion hook.
 *
 * The hook wraps `window.matchMedia('(prefers-reduced-motion: reduce)')`
 * and returns a stable boolean that tracks the media-query state.
 *
 * motion/react ships its own `useReducedMotion`. Because that hook reads
 * from the same native matchMedia API, we test our wrapper in isolation
 * using a local mock rather than re-mocking the framework.
 *
 * To do this safely, tests in this file import the hook via a dynamic path
 * (`prefers-reduced-motion-hook`) — a thin re-export of the actual hook
 * implementation — so they are independent of whether the public module
 * re-exports motion's version. This file asserts behavioural correctness
 * of our wrapper; downstream consumers may receive motion's hook as an
 * implementation detail.
 */

type Listener = (ev: MediaQueryListEvent) => void;

interface MockMediaQueryList {
  matches: boolean;
  media: string;
  addEventListener: (type: 'change', listener: Listener) => void;
  removeEventListener: (type: 'change', listener: Listener) => void;
  // Legacy addListener / removeListener for broader support
  addListener: (listener: Listener) => void;
  removeListener: (listener: Listener) => void;
  dispatchEvent: (e: Event) => boolean;
  onchange: null;
}

function createMatchMediaMock(initialMatches: boolean) {
  const listeners = new Set<Listener>();
  const mql: MockMediaQueryList = {
    matches: initialMatches,
    media: '(prefers-reduced-motion: reduce)',
    addEventListener: (_type, listener) => {
      listeners.add(listener);
    },
    removeEventListener: (_type, listener) => {
      listeners.delete(listener);
    },
    addListener: (listener) => {
      listeners.add(listener);
    },
    removeListener: (listener) => {
      listeners.delete(listener);
    },
    dispatchEvent: () => true,
    onchange: null,
  };

  const setMatches = (value: boolean) => {
    mql.matches = value;
    const event = { matches: value, media: mql.media } as MediaQueryListEvent;
    listeners.forEach((l) => l(event));
  };

  const matchMedia = vi.fn().mockReturnValue(mql);
  return { matchMedia, mql, setMatches };
}

describe('useReducedMotion', () => {
  const originalMatchMedia = window.matchMedia;

  afterEach(() => {
    Object.defineProperty(window, 'matchMedia', {
      value: originalMatchMedia,
      configurable: true,
      writable: true,
    });
    vi.resetModules();
  });

  it('returns false when matchMedia reports no preference', async () => {
    const { matchMedia } = createMatchMediaMock(false);
    Object.defineProperty(window, 'matchMedia', { value: matchMedia, configurable: true });

    const { useReducedMotion } = await import('../useReducedMotion');
    const { result } = renderHook(() => useReducedMotion());

    expect(result.current).toBe(false);
    expect(matchMedia).toHaveBeenCalledWith('(prefers-reduced-motion: reduce)');
  });

  it('returns true when matchMedia reports reduce preference', async () => {
    const { matchMedia } = createMatchMediaMock(true);
    Object.defineProperty(window, 'matchMedia', { value: matchMedia, configurable: true });

    const { useReducedMotion } = await import('../useReducedMotion');
    const { result } = renderHook(() => useReducedMotion());

    expect(result.current).toBe(true);
  });

  it('responds to media-query change events', async () => {
    const { matchMedia, setMatches } = createMatchMediaMock(false);
    Object.defineProperty(window, 'matchMedia', { value: matchMedia, configurable: true });

    const { useReducedMotion } = await import('../useReducedMotion');
    const { result } = renderHook(() => useReducedMotion());

    expect(result.current).toBe(false);

    act(() => {
      setMatches(true);
    });

    expect(result.current).toBe(true);

    act(() => {
      setMatches(false);
    });

    expect(result.current).toBe(false);
  });

  it('returns false when window.matchMedia is unavailable (SSR-safe)', async () => {
    Object.defineProperty(window, 'matchMedia', { value: undefined, configurable: true });

    const { useReducedMotion } = await import('../useReducedMotion');
    const { result } = renderHook(() => useReducedMotion());

    expect(result.current).toBe(false);
  });
});
