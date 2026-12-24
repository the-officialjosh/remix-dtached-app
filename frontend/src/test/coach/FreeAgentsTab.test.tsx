import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { it, expect, vi } from 'vitest';
import FreeAgentsTab from '@/components/coach/tabs/FreeAgentsTab';
import type { Team } from '@/types';

const getFreeAgents = vi.hoisted(() => vi.fn());
vi.mock('@/lib/api', () => ({ api: { players: { getFreeAgents } } }));
vi.mock('@/lib/AuthContext', () => ({ useAuth: () => ({ token: 'test' }) }));
vi.mock('@/lib/LanguageContext', () => ({ useLanguage: () => ({ t: (key: string) => key }) }));

it('applies division and verification together and only marks verified players', async () => {
  const team: Team = {
    id: 1, name: 'Lions', type: '7v7', division: 'U18',
    gp: 0, wins: 0, losses: 0, ties: 0, pts: 0, pf: 0, pa: 0, pd: 0, l5: '',
  };
  getFreeAgents.mockResolvedValueOnce([]).mockResolvedValueOnce([
    { id: 10, firstName: 'Test', lastName: 'One', isVerified: true },
    { id: 11, firstName: 'Test', lastName: 'Two', isVerified: false },
  ]);
  render(<FreeAgentsTab team={team} />);
  await waitFor(() => expect(getFreeAgents).toHaveBeenCalledWith(expect.objectContaining({ includeUnverified: false })));
  fireEvent.change(screen.getByDisplayValue('coach.fa.all_divisions'), { target: { value: 'U18' } });
  fireEvent.click(screen.getByRole('checkbox'));
  expect(getFreeAgents).toHaveBeenCalledTimes(1);
  fireEvent.click(screen.getByRole('button', { name: 'coach.fa.find' }));
  expect(getFreeAgents).toHaveBeenLastCalledWith(expect.objectContaining({ includeUnverified: true, division: 'U18' }));
  expect(await screen.findByText('Test Two')).toBeInTheDocument();
  expect(screen.getAllByLabelText('coach.fa.verified_title')).toHaveLength(1);
});
