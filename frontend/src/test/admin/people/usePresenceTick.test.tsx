import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import { act, render } from '@testing-library/react';
import { usePresenceTick } from '@/components/admin/people/usePresenceTick';

/**
 * The hook itself returns void — it triggers a re-render internally via a
 * state update so relative-time strings tick along with the clock. We
 * instrument a harness component that counts renders and pass that count
 * through as observable state.
 */
function TickHarness({ intervalMs }: { intervalMs?: number }) {
  usePresenceTick(intervalMs);
  // Incrementing a ref inside render body is intentional — it counts every
  // render the hook triggers, including the tick-driven ones.
  TickHarness.renderCount += 1;
  return <div data-testid="tick-count">{TickHarness.renderCount}</div>;
}
TickHarness.renderCount = 0;

beforeEach(() => {
  vi.useFakeTimers();
  TickHarness.renderCount = 0;
});

afterEach(() => {
  vi.useRealTimers();
});

describe('usePresenceTick', () => {
  it('does not re-render synchronously on mount', () => {
    const { getByTestId } = render(<TickHarness />);
    // A single initial render before any timer fires.
    expect(getByTestId('tick-count').textContent).toBe('1');
  });

  it('forces a re-render every 30 seconds by default', () => {
    const { getByTestId } = render(<TickHarness />);
    expect(getByTestId('tick-count').textContent).toBe('1');

    act(() => {
      vi.advanceTimersByTime(30_000);
    });
    expect(getByTestId('tick-count').textContent).toBe('2');

    act(() => {
      vi.advanceTimersByTime(30_000);
    });
    expect(getByTestId('tick-count').textContent).toBe('3');
  });

  it('does not tick before the interval elapses', () => {
    const { getByTestId } = render(<TickHarness />);
    act(() => {
      vi.advanceTimersByTime(29_000);
    });
    // Still the initial render count — no tick has landed.
    expect(getByTestId('tick-count').textContent).toBe('1');
  });

  it('honours a custom interval', () => {
    const { getByTestId } = render(<TickHarness intervalMs={1_000} />);
    expect(getByTestId('tick-count').textContent).toBe('1');
    act(() => {
      vi.advanceTimersByTime(1_000);
    });
    expect(getByTestId('tick-count').textContent).toBe('2');
  });

  it('clears its interval on unmount so no further ticks fire', () => {
    const clearSpy = vi.spyOn(window, 'clearInterval');
    const { unmount, getByTestId } = render(<TickHarness />);
    expect(getByTestId('tick-count').textContent).toBe('1');

    unmount();
    expect(clearSpy).toHaveBeenCalled();

    // After unmount, advancing the clock must not trigger any more renders.
    const countAtUnmount = TickHarness.renderCount;
    act(() => {
      vi.advanceTimersByTime(120_000);
    });
    expect(TickHarness.renderCount).toBe(countAtUnmount);
  });
});
