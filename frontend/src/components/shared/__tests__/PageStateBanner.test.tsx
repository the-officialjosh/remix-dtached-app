import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { render, screen, fireEvent, act } from '@testing-library/react';

vi.mock('motion/react', () => ({
  motion: {
    div: (props: any) => {
      const { initial, animate, transition, exit, ...rest } = props;
      return <div {...rest} />;
    },
  },
}));

import { OfflineBanner, PageErrorState, PageListSkeleton } from '@/components/shared/PageStateBanner';

describe('PageStateBanner', () => {
  const originalOnLine = Object.getOwnPropertyDescriptor(window.navigator, 'onLine');

  afterEach(() => {
    if (originalOnLine) {
      Object.defineProperty(window.navigator, 'onLine', originalOnLine);
    }
  });

  function setOnline(value: boolean) {
    Object.defineProperty(window.navigator, 'onLine', {
      configurable: true,
      get: () => value,
    });
  }

  describe('OfflineBanner', () => {
    it('renders nothing when the browser is online', () => {
      setOnline(true);
      const { container } = render(<OfflineBanner />);
      expect(container).toBeEmptyDOMElement();
    });

    it('surfaces a polite status when the browser goes offline', () => {
      setOnline(false);
      render(<OfflineBanner />);
      const banner = screen.getByRole('status');
      expect(banner).toBeTruthy();
      expect(banner.getAttribute('aria-live')).toBe('polite');
    });

    it('flips to online when the online event fires', () => {
      setOnline(false);
      render(<OfflineBanner />);
      expect(screen.queryByRole('status')).toBeTruthy();
      act(() => {
        setOnline(true);
        window.dispatchEvent(new Event('online'));
      });
      expect(screen.queryByRole('status')).toBeNull();
    });
  });

  describe('PageErrorState', () => {
    it('shows a retry button and fires onRetry when clicked', () => {
      const onRetry = vi.fn();
      render(<PageErrorState onRetry={onRetry} message="Boom" />);
      expect(screen.getByRole('alert')).toBeTruthy();
      expect(screen.getByText('Boom')).toBeTruthy();
      fireEvent.click(screen.getByRole('button'));
      expect(onRetry).toHaveBeenCalledTimes(1);
    });

    it('omits the retry button when onRetry is absent', () => {
      render(<PageErrorState />);
      expect(screen.queryByRole('button')).toBeNull();
    });
  });

  describe('PageListSkeleton', () => {
    it('renders the requested number of placeholder rows', () => {
      const { container } = render(<PageListSkeleton rows={3} />);
      const rows = container.querySelectorAll('.border-b, .border-b-0');
      // Each placeholder row carries border-b (except last:border-0), which
      // still keeps the class token present — so just count top-level children.
      expect(container.firstChild?.childNodes.length).toBe(3);
    });

    it('defaults to 5 rows when no count is provided', () => {
      const { container } = render(<PageListSkeleton />);
      expect(container.firstChild?.childNodes.length).toBe(5);
    });
  });
});
