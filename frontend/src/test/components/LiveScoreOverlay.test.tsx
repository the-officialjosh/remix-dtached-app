import { describe, it, expect } from 'vitest';
import { render, screen } from '@testing-library/react';
import { formatClock, LiveScoreOverlay } from '../../components/shared/LiveScoreOverlay';
import { LanguageProvider } from '../../lib/LanguageContext';
import type { PublicGame } from '../../types/game';

function wrap(ui: React.ReactNode) {
  return render(<LanguageProvider>{ui}</LanguageProvider>);
}

const baseGame: PublicGame = {
  id: 1,
  homeTeam: 'Eagles',
  awayTeam: 'Bears',
  homeTeamId: 1,
  awayTeamId: 2,
  field: 'A',
  type: '7v7',
  startTime: null,
  status: 'LIVE',
  homeScore: 14,
  awayScore: 7,
  period: 2,
  clockSeconds: 245,
};

describe('formatClock', () => {
  it('formats seconds as M:SS', () => {
    expect(formatClock(0)).toBe('0:00');
    expect(formatClock(9)).toBe('0:09');
    expect(formatClock(65)).toBe('1:05');
    expect(formatClock(600)).toBe('10:00');
  });

  it('clamps negative values to 0', () => {
    expect(formatClock(-1)).toBe('0:00');
  });
});

describe('LiveScoreOverlay', () => {
  it('renders scores and clock when LIVE', () => {
    wrap(<LiveScoreOverlay game={baseGame} />);
    expect(screen.getByText('14')).toBeTruthy();
    expect(screen.getByText('7')).toBeTruthy();
    expect(screen.getByText('4:05')).toBeTruthy();
  });

  it('shows HALFTIME label when status is HALFTIME', () => {
    wrap(<LiveScoreOverlay game={{ ...baseGame, status: 'HALFTIME' }} />);
    expect(screen.getByText(/Halftime|Mi-temps/i)).toBeTruthy();
  });

  it('renders status text when not live', () => {
    wrap(<LiveScoreOverlay game={{ ...baseGame, status: 'FINAL' }} />);
    expect(screen.getByText('FINAL')).toBeTruthy();
  });
});
