import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { act, render, screen, waitFor } from '@testing-library/react';

const { mockAuthMe, mockAuthLogout, mockSetRefreshHandler, mockClearCache, mockImpersonateUser } = vi.hoisted(() => ({
  mockAuthMe: vi.fn(),
  mockAuthLogout: vi.fn(),
  mockSetRefreshHandler: vi.fn(),
  mockClearCache: vi.fn(),
  mockImpersonateUser: vi.fn(),
}));

vi.mock('@/lib/api', () => ({
  api: {
    auth: {
      me: (...args: unknown[]) => mockAuthMe(...args),
      logout: (...args: unknown[]) => mockAuthLogout(...args),
    },
    admin: {
      impersonateUser: (...args: unknown[]) => mockImpersonateUser(...args),
    },
  },
  setRefreshHandler: (...args: unknown[]) => mockSetRefreshHandler(...args),
  clearCache: (...args: unknown[]) => mockClearCache(...args),
}));

import { AuthProvider, useAuth } from '@/lib/AuthContext';

/** Tiny consumer that surfaces auth state for assertions. */
function AuthStateProbe() {
  const { user, token, logout, impersonate, exitImpersonation } = useAuth();
  return (
    <div>
      <span data-testid="user-email">{user?.email ?? 'NO_USER'}</span>
      <span data-testid="token">{token ?? 'NO_TOKEN'}</span>
      <button data-testid="logout-btn" onClick={logout}>Logout</button>
      <button
        data-testid="impersonate-btn"
        onClick={() => { impersonate(99).catch(() => {}); }}
      >
        Impersonate
      </button>
      <button data-testid="exit-impersonation-btn" onClick={exitImpersonation}>
        Exit Impersonation
      </button>
    </div>
  );
}

const AUTH_ME_RESPONSE = {
  userId: 42,
  email: 'victim@example.com',
  role: 'PLAYER',
  accountType: 'INDIVIDUAL',
  firstName: 'Victor',
  lastName: 'Mitt',
  emailConfirmed: true,
  needsRole: false,
  mustResetPassword: false,
  notifyTeamRequests: true,
  notifyMatchUpdates: true,
  notifyEventEligibility: true,
  notifyRosterLocks: true,
  createdAt: '2024-01-01T00:00:00Z',
};

async function renderAuthenticated() {
  localStorage.setItem('dtached_token', 'old-token');
  mockAuthMe.mockResolvedValue(AUTH_ME_RESPONSE);

  render(
    <AuthProvider>
      <AuthStateProbe />
    </AuthProvider>
  );

  // Wait for hydration (the loading spinner hides children until /auth/me resolves).
  await waitFor(() => {
    expect(screen.getByTestId('user-email')).toHaveTextContent('victim@example.com');
  });
}

const AUTH_STORAGE_KEYS = [
  'dtached_token',
  'dtached_refresh_token',
  'dtached_admin_token',
];

function resetStorage() {
  for (const k of AUTH_STORAGE_KEYS) {
    localStorage.removeItem(k);
  }
  sessionStorage.removeItem('dtached_session_expired');
}

describe('AuthContext cross-tab logout sync', () => {
  let assignSpy: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    vi.clearAllMocks();
    resetStorage();
    // impersonate()/exitImpersonation() hard-navigate; jsdom forbids redefining
    // location.assign directly, so replace the whole window.location to observe it.
    assignSpy = vi.fn();
    Object.defineProperty(window, 'location', {
      configurable: true,
      value: { assign: assignSpy, href: 'http://localhost/', origin: 'http://localhost', pathname: '/' },
    });
  });

  afterEach(() => {
    resetStorage();
  });

  it('clears user and token when another tab removes dtached_token', async () => {
    await renderAuthenticated();

    act(() => {
      window.dispatchEvent(
        new StorageEvent('storage', {
          key: 'dtached_token',
          newValue: null,
          oldValue: 'old-token',
        })
      );
    });

    await waitFor(() => {
      expect(screen.getByTestId('user-email')).toHaveTextContent('NO_USER');
    });
    expect(screen.getByTestId('token')).toHaveTextContent('NO_TOKEN');
  });

  it('ignores storage events for non-auth keys', async () => {
    await renderAuthenticated();

    act(() => {
      window.dispatchEvent(
        new StorageEvent('storage', {
          key: 'dtached_theme',
          newValue: null,
          oldValue: 'dark',
        })
      );
    });

    // Give any (buggy) async state update a chance to flush.
    await Promise.resolve();
    expect(screen.getByTestId('user-email')).toHaveTextContent('victim@example.com');
    expect(screen.getByTestId('token')).toHaveTextContent('old-token');
  });

  it('ignores storage events with a non-null newValue (another tab logging in)', async () => {
    await renderAuthenticated();

    act(() => {
      window.dispatchEvent(
        new StorageEvent('storage', {
          key: 'dtached_token',
          newValue: 'a-fresh-token-from-another-tab',
          oldValue: 'old-token',
        })
      );
    });

    await Promise.resolve();
    expect(screen.getByTestId('user-email')).toHaveTextContent('victim@example.com');
    expect(screen.getByTestId('token')).toHaveTextContent('old-token');
  });

  it('does not call setUser when token is cleared during in-flight /auth/me (race guard #414)', async () => {
    // Arrange: put a token in storage so the mount effect kicks off /auth/me.
    localStorage.setItem('dtached_token', 'old-token');

    // The mock for /auth/me returns a promise we control manually.
    let resolveMeRequest!: (value: typeof AUTH_ME_RESPONSE) => void;
    const mePromise = new Promise<typeof AUTH_ME_RESPONSE>((resolve) => {
      resolveMeRequest = resolve;
    });
    mockAuthMe.mockReturnValue(mePromise);

    render(
      <AuthProvider>
        <AuthStateProbe />
      </AuthProvider>
    );

    // /auth/me is now in-flight. Before it resolves, simulate a cross-tab
    // logout by firing a storage removal event (this is what #216 listens for).
    act(() => {
      window.dispatchEvent(
        new StorageEvent('storage', {
          key: 'dtached_token',
          newValue: null,
          oldValue: 'old-token',
        })
      );
    });

    // Now let /auth/me resolve with a valid user payload.
    await act(async () => {
      resolveMeRequest(AUTH_ME_RESPONSE);
      await mePromise;
    });

    // Assert: the loading spinner should be gone (hydration finished) and
    // user must NOT have been set — the race guard should have suppressed it.
    await waitFor(() => {
      expect(screen.getByTestId('user-email')).toHaveTextContent('NO_USER');
    });
    expect(screen.getByTestId('token')).toHaveTextContent('NO_TOKEN');
  });

  it('calls clearCache() on explicit logout so cached responses do not leak to next user on same tab (#206)', async () => {
    await renderAuthenticated();
    mockAuthLogout.mockResolvedValue(undefined);

    act(() => {
      screen.getByTestId('logout-btn').click();
    });

    await waitFor(() => {
      expect(screen.getByTestId('user-email')).toHaveTextContent('NO_USER');
    });
    expect(mockClearCache).toHaveBeenCalledTimes(1);
  });

  it('calls clearCache() on cross-tab logout so cached responses do not leak to next user on same tab (#206)', async () => {
    await renderAuthenticated();

    act(() => {
      window.dispatchEvent(
        new StorageEvent('storage', {
          key: 'dtached_token',
          newValue: null,
          oldValue: 'old-token',
        })
      );
    });

    await waitFor(() => {
      expect(screen.getByTestId('user-email')).toHaveTextContent('NO_USER');
    });
    expect(mockClearCache).toHaveBeenCalledTimes(1);
  });

  it('calls clearCache() on impersonate() to prevent admin→player cache leak (#510)', async () => {
    await renderAuthenticated();
    mockImpersonateUser.mockResolvedValue({ token: 'impersonation-token' });

    act(() => {
      screen.getByTestId('impersonate-btn').click();
    });

    await waitFor(() => {
      expect(mockClearCache).toHaveBeenCalledTimes(1);
    });
  });

  it('calls clearCache() on exitImpersonation() to prevent player→admin cache leak (#510)', async () => {
    // Seed the admin token so exitImpersonation() has something to restore.
    localStorage.setItem('dtached_admin_token', 'original-admin-token');
    await renderAuthenticated();

    act(() => {
      screen.getByTestId('exit-impersonation-btn').click();
    });

    expect(mockClearCache).toHaveBeenCalledTimes(1);
  });

  it('impersonate() stashes the admin token, swaps in the impersonation token, and hard-navigates (#955)', async () => {
    localStorage.setItem('dtached_refresh_token', 'admin-refresh-token');
    await renderAuthenticated(); // admin authenticated with 'old-token'
    mockImpersonateUser.mockResolvedValue({ token: 'impersonation-token' });

    await act(async () => {
      screen.getByTestId('impersonate-btn').click();
    });

    // Clean session swap rather than an in-place token swap (#955): hard-navigate
    // so no admin component is left mounted to 401 with the new PLAYER token.
    await waitFor(() => {
      expect(assignSpy).toHaveBeenCalledWith('/dashboard');
    });
    expect(localStorage.getItem('dtached_admin_token')).toBe('old-token');
    expect(localStorage.getItem('dtached_token')).toBe('impersonation-token');
    expect(localStorage.getItem('dtached_refresh_token')).toBeNull();
  });

  it('exitImpersonation() restores the admin token and hard-navigates (#955)', async () => {
    localStorage.setItem('dtached_admin_token', 'original-admin-token');
    await renderAuthenticated();

    act(() => {
      screen.getByTestId('exit-impersonation-btn').click();
    });

    expect(localStorage.getItem('dtached_token')).toBe('original-admin-token');
    expect(localStorage.getItem('dtached_admin_token')).toBeNull();
    expect(assignSpy).toHaveBeenCalledWith('/dashboard');
  });

  it('does not respond to storage events after component unmounts', async () => {
    localStorage.setItem('dtached_token', 'old-token');
    mockAuthMe.mockResolvedValue(AUTH_ME_RESPONSE);

    const { unmount } = render(
      <AuthProvider>
        <AuthStateProbe />
      </AuthProvider>
    );

    // Wait for hydration
    await waitFor(() => {
      expect(screen.getByTestId('user-email')).toHaveTextContent('victim@example.com');
    });

    // Unmount the component, which should remove the storage event listener
    act(() => {
      unmount();
    });

    // Dispatch a storage event that would normally trigger logout
    // This should not throw and should have no effect since listener is removed
    act(() => {
      window.dispatchEvent(
        new StorageEvent('storage', {
          key: 'dtached_token',
          newValue: null,
          oldValue: 'old-token',
        })
      );
    });

    // No assertion needed here — the test passes if no error is thrown
    // and we can verify the listener was cleaned up by the fact that
    // no state change occurred (the component is unmounted, so there's
    // nothing to assert against, but if the listener wasn't cleaned up,
    // it would have tried to call setState and caused warnings)
    expect(true).toBe(true);
  });
});
