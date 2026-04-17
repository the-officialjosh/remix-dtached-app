import React, { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { api, setRefreshHandler } from './apiService';
import { storage } from './storage';

interface User {
  userId: number;
  email: string;
  role: string | null;
  accountType: string | null;
  firstName: string;
  lastName: string;
  photoUrl?: string;
  userTag?: string | null;
  emailConfirmed: boolean;
  needsRole: boolean;
  mustResetPassword: boolean;
  notifyTeamRequests: boolean;
  notifyMatchUpdates: boolean;
  notifyEventEligibility: boolean;
  notifyRosterLocks: boolean;
  createdAt: string | null;
  /** True if the user has a Google (or other OAuth) account linked. */
  oauthLinked: boolean;
}

interface AuthContextType {
  user: User | null;
  token: string | null;
  isAuthenticated: boolean;
  isAdmin: boolean;
  isStaff: boolean;
  isCoach: boolean;
  isImpersonating: boolean;
  login: (email: string, password: string) => Promise<void>;
  register: (data: RegisterData) => Promise<void>;
  socialLogin: (provider: 'google') => Promise<void>;
  selectRole: (role: string) => Promise<void>;
  forceResetPassword: (newPassword: string) => Promise<void>;
  changePassword: (currentPassword: string, newPassword: string) => Promise<void>;
  resendConfirmation: () => Promise<void>;
  refreshUser: () => Promise<void>;
  linkGoogleAccount: () => Promise<void>;
  impersonate: (userId: number) => Promise<void>;
  exitImpersonation: () => void;
  logout: () => void;
  loading: boolean;
}

interface RegisterData {
  email: string;
  password: string;
  firstName: string;
  lastName: string;
}

const AuthContext = createContext<AuthContextType | null>(null);

/** Shape of the raw JSON from /auth/* endpoints (login, register, me, select-role, etc.) */
interface RawAuthResponse {
  userId?: number;
  email: string;
  role?: string | null;
  accountType?: string | null;
  firstName?: string;
  lastName?: string;
  photoUrl?: string;
  userTag?: string | null;
  emailConfirmed?: boolean;
  needsRole?: boolean;
  mustResetPassword?: boolean;
  notifyTeamRequests?: boolean;
  notifyMatchUpdates?: boolean;
  notifyEventEligibility?: boolean;
  notifyRosterLocks?: boolean;
  createdAt?: string;
  token?: string;
  refreshToken?: string;
  oauthLinked?: boolean;
}

function parseUser(data: RawAuthResponse): User {
  return {
    userId: data.userId ?? 0,
    email: data.email,
    role: data.role ?? null,
    accountType: data.accountType ?? null,
    firstName: data.firstName ?? '',
    lastName: data.lastName ?? '',
    photoUrl: data.photoUrl,
    userTag: data.userTag ?? null,
    emailConfirmed: data.emailConfirmed ?? false,
    needsRole: data.needsRole ?? false,
    mustResetPassword: data.mustResetPassword ?? false,
    notifyTeamRequests: data.notifyTeamRequests ?? true,
    notifyMatchUpdates: data.notifyMatchUpdates ?? true,
    notifyEventEligibility: data.notifyEventEligibility ?? true,
    notifyRosterLocks: data.notifyRosterLocks ?? true,
    createdAt: data.createdAt ?? null,
    oauthLinked: data.oauthLinked ?? false,
  };
}

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [token, setToken] = useState<string | null>(() => storage.getToken());
  const [loading, setLoading] = useState(true);

  const logout = useCallback(() => {
    // Revoke refresh token on backend (fire-and-forget)
    const refreshTokenStr = localStorage.getItem('dtached_refresh_token');
    if (refreshTokenStr) {
      api.auth.logout({ refreshToken: refreshTokenStr }).catch(() => {});
    }
    setUser(null);
    setToken(null);
    storage.clearAuth();
  }, []);

  // Silent token refresh — single source of truth for all refresh operations.
  // Registered with apiService via setRefreshHandler so 401 retries use this same function.
  const silentRefresh = useCallback(async (): Promise<string | null> => {
    const refreshTokenStr = storage.getRefreshToken();
    if (!refreshTokenStr) return null;
    try {
      const data = await api.auth.refreshToken({ refreshToken: refreshTokenStr });
      if (data.token) {
        storage.setToken(data.token);
        setToken(data.token);
        if (data.refreshToken) {
          storage.setRefreshToken(data.refreshToken as string);
        }
        return data.token;
      }
      return null;
    } catch {
      sessionStorage.setItem('dtached_session_expired', 'true');
      logout();
      return null;
    }
  }, [logout]);

  // Register silentRefresh as the shared handler so apiService 401 retries use the same mutex
  useEffect(() => {
    setRefreshHandler(silentRefresh);
  }, [silentRefresh]);

  const refreshUser = useCallback(async () => {
    if (!token) return;
    try {
      const data = await api.auth.me();
      setUser(parseUser(data));
    } catch (e) {
      const err = e as { status?: number; data?: { message?: string }; message?: string };
      if (err.status === 401 || err.status === 403) {
        sessionStorage.setItem('dtached_session_expired', 'true');
        logout();
        return;
      }
      sessionStorage.setItem('dtached_session_expired', 'true');
      logout();
    }
  }, [token, logout]);

  // Load user from token on mount
  useEffect(() => {
    if (!token) {
      setLoading(false);
      return;
    }
    refreshUser().finally(() => setLoading(false));
  }, [token, refreshUser]);

  // Silent refresh every 13 minutes (access token is 15 min)
  useEffect(() => {
    if (!token) return;
    const interval = setInterval(silentRefresh, 13 * 60 * 1000);
    return () => clearInterval(interval);
  }, [token, silentRefresh]);

  // Cross-tab logout sync (#216): when another tab clears an auth key via
  // localStorage.removeItem, the browser fires a `storage` event on every
  // *other* same-origin tab. Drop in-memory state so this tab stops showing
  // an authenticated shell. Only reacts to removals (newValue === null) to
  // avoid spurious logout when another tab logs in.
  useEffect(() => {
    const AUTH_KEYS = new Set([
      'dtached_token',
      'dtached_refresh_token',
      'dtached_admin_token',
    ]);
    const handleStorage = (e: StorageEvent) => {
      if (!e.key || !AUTH_KEYS.has(e.key)) return;
      if (e.newValue !== null) return;
      setUser(null);
      setToken(null);
    };
    window.addEventListener('storage', handleStorage);
    return () => window.removeEventListener('storage', handleStorage);
  }, []);

  const handleAuthResponse = (data: unknown) => {
    const resp = data as RawAuthResponse;
    if (resp.token) {
      storage.setToken(resp.token);
      if (resp.refreshToken) storage.setRefreshToken(resp.refreshToken as string);
      setToken(resp.token);
    }
    setUser(parseUser(resp));
  };

  const handleAuthError = (e: unknown, fallbackMsg: string): never => {
    const err = e as { status?: number; data?: { message?: string }; message?: string };
    if (err.status === 429) {
      throw new Error(err.data?.message || 'Too many attempts. Please wait and try again.');
    }
    throw new Error(err.data?.message || err.message || fallbackMsg);
  };

  const login = async (email: string, password: string) => {
    try {
      const data = await api.auth.login({ email: email.toLowerCase().trim(), password });
      handleAuthResponse(data);
    } catch (e) {
      handleAuthError(e, 'Invalid email or password');
    }
  };

  const register = async (regData: RegisterData) => {
    try {
      const data = await api.auth.register({
        email: regData.email.toLowerCase().trim(),
        password: regData.password,
        firstName: regData.firstName.trim(),
        lastName: regData.lastName.trim(),
      });
      handleAuthResponse(data);
    } catch (e) {
      handleAuthError(e, 'Registration failed');
    }
  };

  const selectRole = async (role: string) => {
    if (!token) throw new Error('Not authenticated');
    try {
      const data = await api.auth.selectRole({ role });
      handleAuthResponse(data);
    } catch (e) {
      handleAuthError(e, 'Role selection failed');
    }
  };

  const forceResetPassword = async (newPassword: string) => {
    if (!token) throw new Error('Not authenticated');
    try {
      const data = await api.auth.forceResetPassword({ newPassword });
      handleAuthResponse(data);
    } catch (e) {
      handleAuthError(e, 'Password reset failed');
    }
  };

  const changePassword = async (currentPassword: string, newPassword: string) => {
    if (!token) throw new Error('Not authenticated');
    try {
      const data = await api.auth.changePassword({ currentPassword, newPassword });
      handleAuthResponse(data);
    } catch (e) {
      handleAuthError(e, 'Password change failed');
    }
  };

  const socialLogin = async (provider: 'google') => {
    try {
      // eslint-disable-next-line @typescript-eslint/no-explicit-any
      const google = (window as any).google;
      if (!google?.accounts?.id) {
        throw new Error('Google Sign-In SDK not loaded');
      }

      const clientId = import.meta.env.VITE_GOOGLE_CLIENT_ID || '';

      const response = await new Promise<{ credential: string }>((resolve, reject) => {
        // Initialize with callback for ALL flows (One Tap + button click)
        google.accounts.id.initialize({
          client_id: clientId,
          callback: (res: { credential: string }) => {
            if (res.credential) {
              resolve(res);
            } else {
              reject(new Error('No credential received from Google'));
            }
          },
          cancel_on_tap_outside: false,
        });

        // Try One Tap first (works on desktop, often blocked on mobile)
        google.accounts.id.prompt((notification: { isNotDisplayed: () => boolean; isSkippedMoment: () => boolean }) => {
          if (notification.isNotDisplayed() || notification.isSkippedMoment()) {
            // One Tap blocked — render a hidden button and auto-click it.
            // This uses the standard Sign In With Google button flow which
            // works reliably on both desktop and mobile browsers.
            const container = document.createElement('div');
            container.style.position = 'fixed';
            container.style.top = '-9999px';
            container.style.left = '-9999px';
            document.body.appendChild(container);

            google.accounts.id.renderButton(container, {
              type: 'standard',
              size: 'large',
              theme: 'filled_black',
            });

            // Give the button a moment to render, then click it
            setTimeout(() => {
              const btn = container.querySelector('[role="button"]') as HTMLElement
                || container.querySelector('div[tabindex]') as HTMLElement
                || container.firstElementChild as HTMLElement;
              if (btn) {
                btn.click();
              } else {
                // If we can't find the button, clean up and reject
                document.body.removeChild(container);
                reject(new Error('Google sign-in button could not be rendered'));
              }
              // Clean up the hidden container after a delay
              setTimeout(() => {
                try { document.body.removeChild(container); } catch { /* already removed */ }
              }, 30000);
            }, 100);
          }
        });

        // Timeout after 60 seconds
        setTimeout(() => reject(new Error('Google sign-in timed out')), 60000);
      });

      const data = await api.auth.oauthGoogle({ idToken: response.credential }) as unknown as RawAuthResponse;
      const jwt = data.token as string;
      storage.setToken(jwt);
      setToken(jwt);
      setUser(parseUser(data));
    } catch (err: unknown) {
      throw new Error(err instanceof Error ? err.message : 'Google sign-in failed');
    }
  };

  const resendConfirmation = async () => {
    if (!token) throw new Error('Not authenticated');

    try {
      await api.auth.resendConfirmationAuthed();
    } catch (e) {
      const err = e as { data?: { message?: string } };
      throw new Error(err.data?.message || 'Failed to resend confirmation');
    }
  };

  /**
   * Trigger a Google OAuth popup, obtain an ID token, POST it to
   * /auth/link-oauth, and refresh the user on success.
   *
   * Reuses the same Google accounts SDK flow as socialLogin.
   * Throws with a translated-friendly message on any failure.
   */
  const linkGoogleAccount = async () => {
    if (!token) throw new Error('Not authenticated');
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    const google = (window as any).google;
    if (!google?.accounts?.id) {
      throw new Error('Google Sign-In SDK not loaded');
    }
    const clientId = import.meta.env.VITE_GOOGLE_CLIENT_ID || '';

    const response = await new Promise<{ credential: string }>((resolve, reject) => {
      google.accounts.id.initialize({
        client_id: clientId,
        callback: (res: { credential: string }) => {
          if (res.credential) resolve(res);
          else reject(new Error('No credential received from Google'));
        },
        cancel_on_tap_outside: false,
      });

      google.accounts.id.prompt((notification: { isNotDisplayed: () => boolean; isSkippedMoment: () => boolean }) => {
        if (notification.isNotDisplayed() || notification.isSkippedMoment()) {
          const container = document.createElement('div');
          container.style.position = 'fixed';
          container.style.top = '-9999px';
          container.style.left = '-9999px';
          document.body.appendChild(container);
          google.accounts.id.renderButton(container, { type: 'standard', size: 'large', theme: 'filled_black' });
          setTimeout(() => {
            const btn = container.querySelector('[role="button"]') as HTMLElement
              || container.querySelector('div[tabindex]') as HTMLElement
              || container.firstElementChild as HTMLElement;
            if (btn) {
              btn.click();
            } else {
              document.body.removeChild(container);
              reject(new Error('Google sign-in button could not be rendered'));
            }
            setTimeout(() => {
              try { document.body.removeChild(container); } catch { /* already removed */ }
            }, 30000);
          }, 100);
        }
      });
      setTimeout(() => reject(new Error('Google sign-in timed out')), 60000);
    });

    const data = await api.auth.linkOAuth({ idToken: response.credential }) as unknown as RawAuthResponse;
    // Refresh tokens from the response
    if (data.token) {
      storage.setToken(data.token as string);
      if (data.refreshToken) storage.setRefreshToken(data.refreshToken as string);
      setToken(data.token as string);
    }
    setUser(parseUser(data));
  };

  const isImpersonating = !!storage.getAdminToken();

  const impersonate = async (userId: number) => {
    if (!token) throw new Error('Not authenticated');
    try {
      const data = await api.admin.impersonateUser(userId);
      // Save admin's original token so we can return later
      storage.setAdminToken(token!);
      storage.setToken(data.token);
      storage.remove('dtached_refresh_token');
      setToken(data.token);
      // refreshUser will load the impersonated user's profile
    } catch (e) {
      const err = e as { data?: { message?: string } };
      throw new Error(err.data?.message || 'Impersonation failed');
    }
  };

  const exitImpersonation = () => {
    const adminToken = storage.getAdminToken();
    if (!adminToken) return;
    storage.setToken(adminToken);
    storage.remove('dtached_admin_token');
    setToken(adminToken);
    // refreshUser will restore the admin's profile
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        token,
        isAuthenticated: !!user,
        isAdmin: user?.role === 'ADMIN',
        isStaff: user?.role === 'STAFF',
        isCoach: user?.role === 'COACH' || user?.role === 'TEAM_MANAGER',
        isImpersonating,
        login,
        register,
        socialLogin,
        selectRole,
        forceResetPassword,
        changePassword,
        resendConfirmation,
        refreshUser,
        linkGoogleAccount,
        impersonate,
        exitImpersonation,
        logout,
        loading,
      }}
    >
      {!loading ? children : (
        <div className="min-h-screen bg-surface flex items-center justify-center">
          <div className="w-12 h-12 border-4 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
        </div>
      )}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth must be used within AuthProvider');
  return context;
}
