import { describe, it, expect, vi, beforeEach } from 'vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';

// vi.hoisted so these are initialised before the hoisted vi.mock factories run.
const mocks = vi.hoisted(() => ({
  setAccountType: vi.fn(),
  apply: vi.fn(),
  selectRole: vi.fn(),
  refreshUser: vi.fn(),
  user: {
    needsRole: true,
    accountType: null as string | null,
    role: null as string | null,
    email: 'new@user.com',
  },
}));

vi.mock('../../lib/api', () => ({
  api: {
    me: { setAccountType: mocks.setAccountType },
    coachApplications: { apply: mocks.apply },
  },
}));

vi.mock('../../lib/AuthContext', () => ({
  useAuth: () => ({ user: mocks.user, refreshUser: mocks.refreshUser, selectRole: mocks.selectRole }),
}));

vi.mock('../../lib/LanguageContext', () => ({
  useLanguage: () => ({ t: (k: string) => k }),
}));

import AccountTypeSelection from '../../components/pages/AccountTypeSelection';

const choose = (optionName: RegExp, confirmName: RegExp) => {
  fireEvent.click(screen.getByRole('button', { name: optionName }));
  fireEvent.click(screen.getByRole('button', { name: /continue/i }));
  fireEvent.click(screen.getByRole('button', { name: confirmName }));
};

describe('AccountTypeSelection (#964)', () => {
  beforeEach(() => {
    mocks.setAccountType.mockReset().mockResolvedValue({});
    mocks.apply.mockReset().mockResolvedValue({});
    mocks.selectRole.mockReset().mockResolvedValue(undefined);
    mocks.refreshUser.mockReset().mockResolvedValue(undefined);
    mocks.user = { needsRole: true, accountType: null, role: null, email: 'new@user.com' };
  });

  it('PLAYER → grants the player role immediately and records the account type', async () => {
    render(<AccountTypeSelection />);
    choose(/player account/i, /^confirm$/i);

    await waitFor(() => expect(mocks.selectRole).toHaveBeenCalledWith('PLAYER'));
    expect(mocks.setAccountType).toHaveBeenCalledWith({ accountType: 'PLAYER' });
    expect(mocks.apply).not.toHaveBeenCalled();
  });

  it('COACH → submits a coach application and NEVER assigns a role (the bug fix)', async () => {
    render(<AccountTypeSelection />);
    choose(/coach \/ staff account/i, /submit_request/i);

    await waitFor(() => expect(mocks.apply).toHaveBeenCalledWith({}));
    expect(mocks.setAccountType).toHaveBeenCalledWith({ accountType: 'COACH' });
    expect(mocks.selectRole).not.toHaveBeenCalled();
  });

  it('COACH → tolerates an existing application without surfacing an error', async () => {
    mocks.apply.mockRejectedValue(new Error('You already have a pending or approved application.'));
    render(<AccountTypeSelection />);
    choose(/coach \/ staff account/i, /submit_request/i);

    // The duplicate is swallowed: account type is still set and the user proceeds.
    await waitFor(() => expect(mocks.setAccountType).toHaveBeenCalledWith({ accountType: 'COACH' }));
    expect(screen.queryByText(/already have/i)).toBeNull();
  });

  it('PLAYER → skips role assignment when the user already has a role', async () => {
    mocks.user = { needsRole: false, accountType: null, role: 'PLAYER', email: 'legacy@user.com' };
    render(<AccountTypeSelection />);
    choose(/player account/i, /^confirm$/i);

    await waitFor(() => expect(mocks.setAccountType).toHaveBeenCalledWith({ accountType: 'PLAYER' }));
    expect(mocks.selectRole).not.toHaveBeenCalled();
  });
});
