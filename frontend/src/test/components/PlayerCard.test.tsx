import React from 'react';
import { describe, it, expect, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import { PlayerCard } from '@/components/shared/PlayerCard';
import type { PlayerPublicDTO } from '@/components/shared/PlayerCard';

vi.mock('@/lib/LanguageContext', () => {
  const stableT = (k: string) => k;
  return { useLanguage: () => ({ t: stableT }) };
});

// jsdom does not implement window.location navigation — silence it.
const assignMock = vi.fn();
Object.defineProperty(window, 'location', {
  value: { href: 'https://dtached.com/players/jean-99', assign: assignMock },
  writable: true,
});

function makePlayer(overrides: Partial<PlayerPublicDTO> = {}): PlayerPublicDTO {
  return {
    id: 1,
    scoutingSlug: null,
    firstName: 'Jean',
    lastName: 'Tremblay',
    position: 'QB',
    teamPosition: null,
    number: 7,
    photoUrl: null,
    verified: false,
    team: { id: 10, slug: 'raptors', name: 'Raptors', logoUrl: null },
    ...overrides,
  };
}

// ── Full variant ───────────────────────────────────────────────────────────────

describe('PlayerCard — full variant', () => {
  it('renders player name', () => {
    render(<PlayerCard playerPublicDTO={makePlayer()} variant="full" />);
    expect(screen.getByText('Jean Tremblay')).toBeInTheDocument();
  });

  it('renders position', () => {
    render(<PlayerCard playerPublicDTO={makePlayer()} variant="full" />);
    expect(screen.getByText('QB')).toBeInTheDocument();
  });

  it('renders jersey number with # prefix', () => {
    render(<PlayerCard playerPublicDTO={makePlayer()} variant="full" />);
    expect(screen.getByText('#7')).toBeInTheDocument();
  });

  it('shows verified badge when verified is true', () => {
    render(
      <PlayerCard
        playerPublicDTO={makePlayer({ verified: true })}
        variant="full"
      />,
    );
    expect(
      screen.getByLabelText('public.playerCard.verified'),
    ).toBeInTheDocument();
  });

  it('does NOT show verified badge when verified is false', () => {
    render(
      <PlayerCard
        playerPublicDTO={makePlayer({ verified: false })}
        variant="full"
      />,
    );
    expect(
      screen.queryByLabelText('public.playerCard.verified'),
    ).toBeNull();
  });

  it('renders initials avatar when photoUrl is null', () => {
    render(<PlayerCard playerPublicDTO={makePlayer({ photoUrl: null })} variant="full" />);
    // InitialsAvatar renders "JT" for Jean Tremblay
    expect(screen.getByText('JT')).toBeInTheDocument();
  });

  it('renders an <img> when photoUrl is set', () => {
    render(
      <PlayerCard
        playerPublicDTO={makePlayer({ photoUrl: 'https://cdn.example.com/pic.jpg' })}
        variant="full"
      />,
    );
    const img = screen.getByRole('img');
    expect(img).toHaveAttribute('src', 'https://cdn.example.com/pic.jpg');
  });

  it('renders unaffiliated label when team is null', () => {
    render(
      <PlayerCard
        playerPublicDTO={makePlayer({ team: null })}
        variant="full"
      />,
    );
    expect(screen.getByText('public.playerCard.unaffiliated')).toBeInTheDocument();
  });

  it('renders team name when team is present', () => {
    render(<PlayerCard playerPublicDTO={makePlayer()} variant="full" />);
    expect(screen.getByText('Raptors')).toBeInTheDocument();
  });

  it('wraps in <a> when interactive=true and scoutingSlug is set', () => {
    render(
      <PlayerCard
        playerPublicDTO={makePlayer({ scoutingSlug: 'jean-99' })}
        variant="full"
        interactive={true}
      />,
    );
    const link = screen.getByRole('link');
    expect(link).toHaveAttribute('href', '/players/jean-99');
  });

  it('does NOT render a link when interactive=false', () => {
    render(
      <PlayerCard
        playerPublicDTO={makePlayer({ scoutingSlug: 'jean-99' })}
        variant="full"
        interactive={false}
      />,
    );
    expect(screen.queryByRole('link')).toBeNull();
  });

  it('falls back to privacy label when name fields are null', () => {
    render(
      <PlayerCard
        playerPublicDTO={makePlayer({ firstName: null, lastName: null })}
        variant="full"
      />,
    );
    expect(
      screen.getByText('public.player.privacy.hidden'),
    ).toBeInTheDocument();
  });
});

// ── Compact variant ────────────────────────────────────────────────────────────

describe('PlayerCard — compact variant', () => {
  it('renders player name in compact form', () => {
    render(<PlayerCard playerPublicDTO={makePlayer()} variant="compact" />);
    expect(screen.getByText('Jean Tremblay')).toBeInTheDocument();
  });

  it('shows verified badge when verified is true in compact', () => {
    render(
      <PlayerCard
        playerPublicDTO={makePlayer({ verified: true })}
        variant="compact"
      />,
    );
    expect(
      screen.getByLabelText('public.playerCard.verified'),
    ).toBeInTheDocument();
  });

  it('does NOT show verified badge when verified is false in compact', () => {
    render(
      <PlayerCard
        playerPublicDTO={makePlayer({ verified: false })}
        variant="compact"
      />,
    );
    expect(
      screen.queryByLabelText('public.playerCard.verified'),
    ).toBeNull();
  });

  it('renders initials avatar when photoUrl is null in compact', () => {
    render(
      <PlayerCard
        playerPublicDTO={makePlayer({ photoUrl: null })}
        variant="compact"
      />,
    );
    expect(screen.getByText('JT')).toBeInTheDocument();
  });

  it('wraps in <a> when interactive=true and scoutingSlug is set (compact)', () => {
    render(
      <PlayerCard
        playerPublicDTO={makePlayer({ scoutingSlug: 'jean-99' })}
        variant="compact"
        interactive={true}
      />,
    );
    const link = screen.getByRole('link');
    expect(link).toHaveAttribute('href', '/players/jean-99');
  });

  it('does NOT render a link when interactive=false (compact)', () => {
    render(
      <PlayerCard
        playerPublicDTO={makePlayer({ scoutingSlug: 'jean-99' })}
        variant="compact"
        interactive={false}
      />,
    );
    expect(screen.queryByRole('link')).toBeNull();
  });
});

// ── D.13 mobile regression ─────────────────────────────────────────────────────

describe('PlayerCard — D.13 mobile-first layout', () => {
  // Full variant: photo/avatar must use w-40 h-40 base (mobile) scaling up
  // to w-48 h-48 at lg. If this class disappears the card shrinks too small
  // on 360 px viewports and loses its hero presence.
  it('full variant photo img carries mobile-first size classes', () => {
    render(
      <PlayerCard
        playerPublicDTO={makePlayer({ photoUrl: 'https://cdn.example.com/p.jpg' })}
        variant="full"
      />,
    );
    const img = screen.getByRole('img');
    expect(img.className).toContain('w-40');
    expect(img.className).toContain('h-40');
    expect(img.className).toContain('lg:w-48');
    expect(img.className).toContain('lg:h-48');
  });

  // Full variant initials avatar must use the same sizing so the layout
  // is stable when photoUrl is null (the common case for new players).
  it('full variant initials avatar carries mobile-first size classes', () => {
    render(
      <PlayerCard
        playerPublicDTO={makePlayer({ photoUrl: null })}
        variant="full"
      />,
    );
    // The initials div is aria-hidden; grab by text content "JT"
    const avatar = screen.getByText('JT');
    expect(avatar.className).toContain('w-40');
    expect(avatar.className).toContain('h-40');
  });
});
