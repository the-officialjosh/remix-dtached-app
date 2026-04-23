import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render } from '@testing-library/react';

/**
 * Integration check: every visible text node on the auth pages must be a
 * translated string, never a raw `namespace.key` like `auth.sign_in` or
 * `form.placeholder.email`. We render each page under a real
 * LanguageProvider — once in FR (the project default), once in EN — and
 * scan the DOM for dotted lowercase tokens.
 *
 * The LanguageProvider reads its initial language from localStorage, so
 * we seed `dtached-lang` before each render.
 */

// Stub motion.* so tests don't wait for framer-motion animations.
vi.mock('motion/react', () => ({
  motion: new Proxy(
    {},
    {
      get: () => (props: Record<string, unknown>) => {
        const { initial, animate, transition, exit, variants, whileHover, whileTap, ...rest } = props;
        return React.createElement('div', rest);
      },
    },
  ),
}));

// AppleSignInButton pulls in external SDK globals — render a stub.
vi.mock('@/components/shared/AppleSignInButton', () => ({
  default: () => React.createElement('div', { 'data-testid': 'apple-stub' }),
}));

// Auth pages call useAuth/api on load. Mock the context + api surface.
vi.mock('@/lib/AuthContext', () => ({
  useAuth: () => ({
    login: vi.fn(),
    register: vi.fn(),
    socialLogin: vi.fn(),
  }),
}));

vi.mock('@/lib/api', () => ({
  API_URL: 'http://localhost:8080/api',
  api: {
    auth: {
      login: vi.fn(),
      forgotPassword: vi.fn(),
      resetPassword: vi.fn(),
    },
    twoFactor: { authenticate: vi.fn() },
    passkeys: { loginBegin: vi.fn(), loginFinish: vi.fn() },
  },
}));

import { LanguageProvider } from '@/lib/LanguageContext';
import LoginPage from '@/components/pages/LoginPage';
import RegisterPage from '@/components/pages/RegisterPage';
import ForgotPasswordPage from '@/components/pages/ForgotPasswordPage';
import ResetPasswordPage from '@/components/pages/ResetPasswordPage';

/**
 * A raw-key leak looks like the literal text `auth.sign_in` or
 * `form.placeholder.email` appearing in the DOM. The regex rejects
 * plain sentences (which have spaces) and keeps segment-style keys.
 *
 * We accept underscores inside a segment because virtually every real
 * translation key in `translations/*.ts` uses `snake_case`.
 */
const RAW_KEY_PATTERN = /^[a-z][a-zA-Z0-9_]*(\.[a-z][a-zA-Z0-9_]*)+$/;

function assertNoRawKeys(container: HTMLElement) {
  // textContent flattens the DOM into a single string. Splitting on
  // whitespace gives us individual tokens — anything still matching the
  // dotted-key pattern is a leak.
  const allText = container.textContent ?? '';
  const words = allText.split(/\s+/).filter(Boolean);
  const leaks = words.filter((w) => RAW_KEY_PATTERN.test(w));
  expect(leaks).toEqual([]);
}

function renderWith(language: 'fr' | 'en', ui: React.ReactElement) {
  localStorage.setItem('dtached-lang', language);
  const result = render(<LanguageProvider>{ui}</LanguageProvider>);
  return result;
}

beforeEach(() => {
  localStorage.clear();
  sessionStorage.clear();
});

describe('Auth pages i18n — no raw-key leaks', () => {
  const languages: Array<'fr' | 'en'> = ['fr', 'en'];
  const noop = () => {};

  for (const lang of languages) {
    describe(`language=${lang}`, () => {
      it('LoginPage renders without raw translation keys', () => {
        const { container } = renderWith(
          lang,
          <LoginPage onSwitchToRegister={noop} onForgotPassword={noop} />,
        );
        assertNoRawKeys(container);
      });

      it('RegisterPage renders without raw translation keys', () => {
        const { container } = renderWith(
          lang,
          <RegisterPage onSwitchToLogin={noop} />,
        );
        assertNoRawKeys(container);
      });

      it('ForgotPasswordPage renders without raw translation keys', () => {
        const { container } = renderWith(
          lang,
          <ForgotPasswordPage onBack={noop} />,
        );
        assertNoRawKeys(container);
      });

      it('ResetPasswordPage renders without raw translation keys', () => {
        const { container } = renderWith(
          lang,
          <ResetPasswordPage token="dummy-token" onBack={noop} />,
        );
        assertNoRawKeys(container);
      });
    });
  }

  it('FR and EN produce different rendered copy for LoginPage heading', () => {
    const fr = renderWith(
      'fr',
      <LoginPage onSwitchToRegister={noop} />,
    );
    const frHeading = fr.container.querySelector('h1')?.textContent;
    fr.unmount();

    const en = renderWith(
      'en',
      <LoginPage onSwitchToRegister={noop} />,
    );
    const enHeading = en.container.querySelector('h1')?.textContent;

    expect(frHeading).toBeTruthy();
    expect(enHeading).toBeTruthy();
    expect(frHeading).not.toBe(enHeading);
  });
});
