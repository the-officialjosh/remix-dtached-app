import { describe, it, expect } from 'vitest';
import { playerMatchesDivision } from '../../components/coach/tabs/EventsTab';
import type { Player } from '../../types';

// Minimal Player factory — only the fields the predicate reads matter; the rest
// satisfy the required shape.
const player = (over: Partial<Player>): Player =>
  ({
    id: 1,
    name: 'Test Player',
    teamName: 'Team',
    number: 0,
    position: 'WR',
    totalYards: 0,
    totalCatches: 0,
    totalInterceptions: 0,
    totalTouchdowns: 0,
    ...over,
  }) as Player;

describe('playerMatchesDivision (#962)', () => {
  it('matches any division in the full divisionNames set', () => {
    const p = player({ divisionNames: ['U14', 'U16'], divisionName: 'U14' });
    expect(playerMatchesDivision(p, 'U14')).toBe(true);
    expect(playerMatchesDivision(p, 'U16')).toBe(true);
  });

  it('surfaces a multi-division player under their secondary division (the bug)', () => {
    // Pre-fix: the roster filter compared only the single primary divisionName, so a
    // U16 player whose arbitrary primary resolved to U14 was hidden when filtering U16.
    const p = player({ divisionNames: ['U14', 'U16'], divisionName: 'U14' });
    expect(playerMatchesDivision(p, 'U16')).toBe(true);
  });

  it('is case-insensitive', () => {
    expect(playerMatchesDivision(player({ divisionNames: ['U16'] }), 'u16')).toBe(true);
  });

  it('falls back to the single divisionName when divisionNames is absent', () => {
    expect(playerMatchesDivision(player({ divisionName: 'U18' }), 'U18')).toBe(true);
  });

  it('returns false when the player holds no matching division', () => {
    expect(playerMatchesDivision(player({ divisionNames: ['U14'] }), 'U16')).toBe(false);
    expect(playerMatchesDivision(player({}), 'U16')).toBe(false);
  });
});
