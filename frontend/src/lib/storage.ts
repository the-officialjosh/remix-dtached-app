/**
 * Centralized storage abstraction.
 * All localStorage access goes through here — single place to:
 * - Change key names
 * - Migrate to secure storage (React Native AsyncStorage)
 * - Mock in tests
 */

const KEYS = {
  TOKEN: 'dtached_token',
  REFRESH_TOKEN: 'dtached_refresh_token',
  ADMIN_TOKEN: 'dtached_admin_token',
  LANGUAGE: 'dtached_lang',
  THEME: 'dtached_theme',
} as const;

export const storage = {
  // ── Auth tokens ───────────────────────────────────────
  getToken: (): string | null => localStorage.getItem(KEYS.TOKEN),
  setToken: (token: string) => localStorage.setItem(KEYS.TOKEN, token),

  getRefreshToken: (): string | null => localStorage.getItem(KEYS.REFRESH_TOKEN),
  setRefreshToken: (token: string) => localStorage.setItem(KEYS.REFRESH_TOKEN, token),

  getAdminToken: (): string | null => localStorage.getItem(KEYS.ADMIN_TOKEN),
  setAdminToken: (token: string) => localStorage.setItem(KEYS.ADMIN_TOKEN, token),

  clearAuth: () => {
    localStorage.removeItem(KEYS.TOKEN);
    localStorage.removeItem(KEYS.REFRESH_TOKEN);
    localStorage.removeItem(KEYS.ADMIN_TOKEN);
  },

  // ── Preferences ───────────────────────────────────────
  getLanguage: (): string | null => localStorage.getItem(KEYS.LANGUAGE),
  setLanguage: (lang: string) => localStorage.setItem(KEYS.LANGUAGE, lang),

  getTheme: (): string | null => localStorage.getItem(KEYS.THEME),
  setTheme: (theme: string) => localStorage.setItem(KEYS.THEME, theme),

  // ── Generic (for onboarding, etc.) ────────────────────
  get: (key: string): string | null => localStorage.getItem(key),
  set: (key: string, value: string) => localStorage.setItem(key, value),
  remove: (key: string) => localStorage.removeItem(key),
};
