import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { render, act, cleanup } from '@testing-library/react';
import React, { useState } from 'react';

import { useDrawerA11y } from '../../lib/hooks/useDrawerA11y';

/**
 * Behavioural tests for the #889 drawer a11y kit.
 * Covers: focus moves into the dialog on open, ESC fires onClose, and focus
 * is restored to the trigger on close.
 */

function Harness({ onClose }: { onClose: () => void }) {
  const [open, setOpen] = useState(false);
  const ref = useDrawerA11y<HTMLDivElement>({
    open,
    onClose: () => {
      onClose();
      setOpen(false);
    },
  });
  return (
    <div>
      <button type="button" data-testid="opener" onClick={() => setOpen(true)}>
        open
      </button>
      {open && (
        <div ref={ref} role="dialog" aria-modal="true" aria-label="test dialog">
          <button type="button" data-testid="first">first</button>
          <button type="button" data-testid="last">last</button>
        </div>
      )}
    </div>
  );
}

describe('useDrawerA11y', () => {
  beforeEach(() => {
    // Make rAF synchronous for deterministic focus timing.
    vi.spyOn(window, 'requestAnimationFrame').mockImplementation((cb: FrameRequestCallback): number => {
      cb(0);
      return 0;
    });
  });

  afterEach(() => {
    cleanup();
    vi.restoreAllMocks();
  });

  it('moves focus into the dialog on open and restores it on close', () => {
    const onClose = vi.fn();
    const { getByTestId } = render(<Harness onClose={onClose} />);
    const opener = getByTestId('opener') as HTMLButtonElement;

    opener.focus();
    expect(document.activeElement).toBe(opener);

    act(() => {
      opener.click();
    });

    expect(document.activeElement).toBe(getByTestId('first'));

    // ESC closes and returns focus to the opener.
    act(() => {
      document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    });

    expect(onClose).toHaveBeenCalledTimes(1);
    expect(document.activeElement).toBe(opener);
  });
});
