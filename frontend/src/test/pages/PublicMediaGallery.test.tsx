import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';

/**
 * Public media gallery — issue #797 / G.5.
 * Verifies page fetch, render, load-more pagination, and lightbox open/close.
 */

const { mockEventMedia, mockPlayerMedia, mockTeamMedia } = vi.hoisted(() => ({
  mockEventMedia: vi.fn(),
  mockPlayerMedia: vi.fn(),
  mockTeamMedia: vi.fn(),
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

vi.mock('@/lib/api/media', () => ({
  publicApi: {
    eventMedia: mockEventMedia,
    playerMedia: mockPlayerMedia,
    teamMedia: mockTeamMedia,
  },
}));

import PublicMediaGallery from '@/components/pages/public/PublicMediaGallery';

const makePage = (items: Array<{ id: number; url: string; type?: string; caption?: string | null }>, page = 0, totalPages = 1) => ({
  content: items.map((it) => ({
    id: it.id,
    url: it.url,
    type: it.type ?? 'PHOTO',
    album: null,
    caption: it.caption ?? null,
    publishedAt: '2026-01-01T00:00:00Z',
  })),
  page,
  size: 20,
  totalElements: items.length * totalPages,
  totalPages,
});

describe('PublicMediaGallery', () => {
  beforeEach(() => {
    mockEventMedia.mockReset();
    mockPlayerMedia.mockReset();
    mockTeamMedia.mockReset();
  });

  it('renders items returned by the event endpoint', async () => {
    mockEventMedia.mockResolvedValue(makePage([
      { id: 1, url: 'https://cdn/1.jpg', caption: 'Alpha' },
      { id: 2, url: 'https://cdn/2.jpg', caption: 'Beta' },
    ]));

    render(<PublicMediaGallery entityType="event" slug="cup" />);

    await waitFor(() => {
      expect(screen.getByAltText('Alpha')).toBeInTheDocument();
    });
    expect(screen.getByAltText('Beta')).toBeInTheDocument();
    expect(mockEventMedia).toHaveBeenCalledWith('cup', 0, 20);
  });

  it('shows empty state when the first page is empty', async () => {
    mockPlayerMedia.mockResolvedValue(makePage([], 0, 0));

    render(<PublicMediaGallery entityType="player" slug="jane" />);

    await waitFor(() => {
      expect(screen.getByText('public.media.empty')).toBeInTheDocument();
    });
  });

  it('appends the next page when Load more is clicked', async () => {
    mockTeamMedia
      .mockResolvedValueOnce(makePage([{ id: 1, url: 'https://cdn/1.jpg', caption: 'first' }], 0, 2))
      .mockResolvedValueOnce(makePage([{ id: 2, url: 'https://cdn/2.jpg', caption: 'second' }], 1, 2));

    render(<PublicMediaGallery entityType="team" slug="alpha" />);

    await waitFor(() => {
      expect(screen.getByAltText('first')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByText('public.media.loadMore'));

    await waitFor(() => {
      expect(screen.getByAltText('second')).toBeInTheDocument();
    });
    // The first item remains — pagination appends rather than replaces.
    expect(screen.getByAltText('first')).toBeInTheDocument();
  });

  it('opens the lightbox when an item is clicked', async () => {
    mockEventMedia.mockResolvedValue(makePage([
      { id: 1, url: 'https://cdn/1.jpg', caption: 'Tile' },
    ]));

    render(<PublicMediaGallery entityType="event" slug="cup" />);

    await waitFor(() => {
      expect(screen.getByAltText('Tile')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByLabelText('Tile'));

    await waitFor(() => {
      expect(screen.getByRole('dialog')).toBeInTheDocument();
    });
  });
});
