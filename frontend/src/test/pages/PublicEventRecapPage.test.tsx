import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';

/**
 * Public event recap page — issue #810 / G.14.
 * Verifies it fetches by slug, renders title + body on success, and falls
 * back to the not-found message when the backend returns a 404.
 */

const { mockByEventSlug } = vi.hoisted(() => ({
  mockByEventSlug: vi.fn(),
}));

vi.mock('motion/react', () => ({
  motion: new Proxy({}, {
    get: () => (props: Record<string, unknown>) => {
      const { initial: _i, animate: _a, transition: _tr, exit: _e, ...rest } = props;
      return React.createElement('div', rest);
    },
  }),
  AnimatePresence: ({ children }: { children: React.ReactNode }) =>
    React.createElement(React.Fragment, null, children),
}));

vi.mock('@/lib/LanguageContext', () => {
  const stableT = (k: string) => k;
  const ctx = { t: stableT };
  return { useLanguage: () => ctx };
});

vi.mock('@/lib/api/recap', () => ({
  publicRecapsApi: { byEventSlug: mockByEventSlug },
}));

import PublicEventRecapPage from '@/components/pages/PublicEventRecapPage';

describe('PublicEventRecapPage', () => {
  beforeEach(() => {
    mockByEventSlug.mockReset();
  });

  it('renders recap title and body when fetch resolves', async () => {
    mockByEventSlug.mockResolvedValue({
      id: 1,
      eventId: 99,
      title: 'Spring Cup Recap',
      bodyMarkdown: '# Heading\n\nPara body.',
      status: 'PUBLISHED',
      publishedAt: '2026-04-01T10:00:00Z',
      updatedAt: '2026-04-01T10:00:00Z',
    });

    render(<PublicEventRecapPage slug="spring-cup" />);

    await waitFor(() => {
      expect(screen.getByText('Spring Cup Recap')).toBeInTheDocument();
    });
    expect(screen.getByText(/Para body\./)).toBeInTheDocument();
    expect(mockByEventSlug).toHaveBeenCalledWith('spring-cup');
  });

  it('shows not-found message when the fetch rejects', async () => {
    mockByEventSlug.mockRejectedValue(new Error('404'));

    render(<PublicEventRecapPage slug="missing" />);

    await waitFor(() => {
      expect(screen.getByText('public.recap.notFound')).toBeInTheDocument();
    });
  });
});
