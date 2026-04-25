import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { renderHook, act } from '@testing-library/react';

const reduceMotionRef = { current: false };
vi.mock('@/lib/useReducedMotion', () => ({
  useReducedMotion: () => reduceMotionRef.current,
}));

import { useRotatingWindow } from '@/components/sponsors/useRotatingWindow';

describe('useRotatingWindow', () => {
  beforeEach(() => {
    reduceMotionRef.current = false;
    vi.useFakeTimers();
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('returns all items unchanged when items.length <= windowSize', () => {
    const items = ['a', 'b'];
    const { result } = renderHook(() => useRotatingWindow(items, 3, 1000));
    expect(result.current).toEqual(['a', 'b']);
  });

  it('returns the first N items when reduced motion is enabled', () => {
    reduceMotionRef.current = true;
    const items = ['a', 'b', 'c', 'd', 'e'];
    const { result } = renderHook(() => useRotatingWindow(items, 3, 1000));
    expect(result.current).toEqual(['a', 'b', 'c']);

    // Advancing time should NOT rotate when reduced-motion is on.
    act(() => {
      vi.advanceTimersByTime(5000);
    });
    expect(result.current).toEqual(['a', 'b', 'c']);
  });

  it('advances the visible window by one each interval tick', () => {
    const items = ['a', 'b', 'c', 'd', 'e'];
    const { result } = renderHook(() => useRotatingWindow(items, 3, 1000));

    expect(result.current).toEqual(['a', 'b', 'c']);

    act(() => {
      vi.advanceTimersByTime(1000);
    });
    expect(result.current).toEqual(['b', 'c', 'd']);

    act(() => {
      vi.advanceTimersByTime(1000);
    });
    expect(result.current).toEqual(['c', 'd', 'e']);

    // Wrap-around: after the next tick, offset % 5 = 3 → [d, e, a]
    act(() => {
      vi.advanceTimersByTime(1000);
    });
    expect(result.current).toEqual(['d', 'e', 'a']);
  });

  it('clears the interval on unmount', () => {
    const clearSpy = vi.spyOn(window, 'clearInterval');
    const items = ['a', 'b', 'c', 'd', 'e'];
    const { unmount } = renderHook(() => useRotatingWindow(items, 3, 1000));

    unmount();
    expect(clearSpy).toHaveBeenCalled();
    clearSpy.mockRestore();
  });

  it('does not rotate when intervalMs <= 0', () => {
    const items = ['a', 'b', 'c', 'd', 'e'];
    const { result } = renderHook(() => useRotatingWindow(items, 3, 0));

    expect(result.current).toEqual(['a', 'b', 'c']);

    act(() => {
      vi.advanceTimersByTime(10_000);
    });
    expect(result.current).toEqual(['a', 'b', 'c']);
  });

  it('returns an empty array when windowSize <= 0 or items is empty', () => {
    const { result: resultZero } = renderHook(() => useRotatingWindow(['a', 'b'], 0, 1000));
    expect(resultZero.current).toEqual([]);

    const { result: resultEmpty } = renderHook(() => useRotatingWindow<string>([], 3, 1000));
    expect(resultEmpty.current).toEqual([]);
  });
});
