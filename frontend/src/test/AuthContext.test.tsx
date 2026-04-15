import { describe, it, expect, vi, beforeEach, afterEach, beforeAll } from 'vitest';
import { act, render, screen, waitFor } from '@testing-library/react';

// Some dev harnesses report a broken `localStorage`; install an in-memory shim
// defensively before tests import anything that touches it. No-op in CI where
// jsdom supplies a working Storage. Each shim owns its own Map so localStorage
// and sessionStorage stay isolated from each other.
function createStorageShim(): Storage {
  const store = new Map<string, string>();
  return {
    get length() { return store.size; },
    clear: () => store.clear(),
    getItem: (k: string) => (store.has(k) ? store.get(k)! : null),
    setItem: (k: string, v: string) => { store.set(k, String(v)); },
    removeItem: (k: string) => { store.delete(k); },
    key: (i: number) => Array.from(store.keys())[i] ?? null,
  };
}

beforeAll(() => {
  const hasApi =
    typeof localStorage?.setItem === 'function' &&
    typeof localStorage?.getItem === 'function' &&
    typeof localStorage?.removeItem === 'function';
  if (!hasApi) {
    Object.defineProperty(globalThis, 'localStorage', { value: createStorageShim(), configurable: true });
    Object.defineProperty(globalThis, 'sessionStorage', { value: createStorageShim(), configurable: true });
  }
});

const { mockAuthMe, mockSetRefreshHandler } = vi.hoisted(() => ({
  mockAuthMe: vi.fn(),
  mockSetRefreshHandler: vi.fn(),
}));

vi.mock('../lib/apiService', () => ({
  api: {
    auth: {
      me: (...args: unknown[]) => mockAuthMe(...args),
    },
  },
  setRefreshHandler: (...args: unknown[]) => mockSetRefreshHandler(...args),
}));

import { AuthProvider, useAuth } from '../lib/AuthContext';

/** Tiny consumer that surfaces auth state for assertions. */
function AuthStateProbe() {
  const { user, token } = useAuth();
  return (
    <div>
      <span data-testid="user-email">{user?.email ?? 'NO_USER'}</span>
      <span data-testid="token">{token ?? 'NO_TOKEN'}</span>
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
  beforeEach(() => {
    vi.clearAllMocks();
    resetStorage();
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
});
