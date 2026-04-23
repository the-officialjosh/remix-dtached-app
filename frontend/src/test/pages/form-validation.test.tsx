import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';

/**
 * Form-validation tests for the three auth pages that do their own
 * client-side checks. We exercise both the React-driven setError path
 * (mismatched / too-short passwords) and the HTML-native required path
 * (empty required fields short-circuit the submit handler).
 */

// Hoist mocks so ESM-style imports see them.
const { mockLogin, mockRegister, mockResetPassword } = vi.hoisted(() => ({
  mockLogin: vi.fn(),
  mockRegister: vi.fn(),
  mockResetPassword: vi.fn(),
}));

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

vi.mock('@/components/shared/AppleSignInButton', () => ({
  default: () => React.createElement('div', { 'data-testid': 'apple-stub' }),
}));

vi.mock('@/lib/AuthContext', () => ({
  useAuth: () => ({
    login: mockLogin,
    register: mockRegister,
    socialLogin: vi.fn(),
  }),
}));

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: (k: string) => k }),
}));

vi.mock('@/lib/api', () => ({
  API_URL: 'http://localhost:8080/api',
  api: {
    auth: {
      login: mockLogin,
      resetPassword: mockResetPassword,
      forgotPassword: vi.fn(),
    },
    twoFactor: { authenticate: vi.fn() },
    passkeys: { loginBegin: vi.fn(), loginFinish: vi.fn() },
  },
}));

import LoginPage from '@/components/pages/LoginPage';
import RegisterPage from '@/components/pages/RegisterPage';
import ResetPasswordPage from '@/components/pages/ResetPasswordPage';

beforeEach(() => {
  vi.clearAllMocks();
});

describe('LoginPage validation', () => {
  it('does not submit when email is empty (HTML required guard)', () => {
    render(<LoginPage onSwitchToRegister={() => {}} />);
    // Fill password only, leave email empty.
    fireEvent.change(screen.getByPlaceholderText('form.placeholder.password_dots'), {
      target: { value: 'password123' },
    });
    fireEvent.click(screen.getByText('auth.sign_in'));
    expect(mockLogin).not.toHaveBeenCalled();
  });

  it('does not submit when password is empty (HTML required guard)', () => {
    render(<LoginPage onSwitchToRegister={() => {}} />);
    fireEvent.change(screen.getByPlaceholderText('form.placeholder.email'), {
      target: { value: 'user@example.com' },
    });
    fireEvent.click(screen.getByText('auth.sign_in'));
    expect(mockLogin).not.toHaveBeenCalled();
  });

  it('marks the email input invalid when the value is not a valid email', () => {
    render(<LoginPage onSwitchToRegister={() => {}} />);
    const email = screen.getByPlaceholderText('form.placeholder.email') as HTMLInputElement;
    fireEvent.change(email, { target: { value: 'not-an-email' } });
    // `type="email"` — jsdom reports invalid via validity.typeMismatch.
    expect(email.validity.valid).toBe(false);
    expect(email.validity.typeMismatch).toBe(true);
  });

  it('declares a minLength=8 on the password input', () => {
    render(<LoginPage onSwitchToRegister={() => {}} />);
    const password = screen.getByPlaceholderText('form.placeholder.password_dots') as HTMLInputElement;
    // `tooShort` only fires after the user has interacted with the field,
    // which jsdom doesn't reliably simulate via fireEvent.change. The
    // declared attribute is the contract we care about.
    expect(password.minLength).toBe(8);
    expect(password.required).toBe(true);
  });

  it('surfaces a failed-login error message from the API', async () => {
    mockLogin.mockRejectedValueOnce(new Error('Invalid email or password'));
    render(<LoginPage onSwitchToRegister={() => {}} />);
    fireEvent.change(screen.getByPlaceholderText('form.placeholder.email'), {
      target: { value: 'bad@example.com' },
    });
    fireEvent.change(screen.getByPlaceholderText('form.placeholder.password_dots'), {
      target: { value: 'wrong_password' },
    });
    fireEvent.click(screen.getByText('auth.sign_in'));
    await waitFor(() => {
      expect(screen.getByText('Invalid email or password')).toBeTruthy();
    });
  });
});

describe('RegisterPage validation', () => {
  function fillBaseFields() {
    fireEvent.change(screen.getAllByPlaceholderText('auth.first_name')[0], {
      target: { value: 'Grace' },
    });
    fireEvent.change(screen.getAllByPlaceholderText('auth.last_name')[0], {
      target: { value: 'Hopper' },
    });
    fireEvent.change(screen.getByPlaceholderText('form.placeholder.email'), {
      target: { value: 'grace@example.com' },
    });
  }

  it('shows passwords_no_match error and does not call register on mismatch', async () => {
    const { container } = render(<RegisterPage onSwitchToLogin={() => {}} />);
    fillBaseFields();
    fireEvent.change(screen.getByPlaceholderText('auth.min_chars'), {
      target: { value: 'longenough1' },
    });
    fireEvent.change(screen.getAllByPlaceholderText('auth.confirm_password')[0], {
      target: { value: 'differentone' },
    });
    // fireEvent.submit on the form bypasses HTML-level validation so the
    // React handler runs and setError fires.
    const form = container.querySelector('form') as HTMLFormElement;
    fireEvent.submit(form);

    await waitFor(() => {
      expect(screen.getByText('auth.passwords_no_match')).toBeTruthy();
    });
    expect(mockRegister).not.toHaveBeenCalled();
  });

  it('disables the submit button when the password is too short', () => {
    render(<RegisterPage onSwitchToLogin={() => {}} />);
    fillBaseFields();
    fireEvent.change(screen.getByPlaceholderText('auth.min_chars'), {
      target: { value: 'short' },
    });
    fireEvent.change(screen.getAllByPlaceholderText('auth.confirm_password')[0], {
      target: { value: 'short' },
    });
    const submit = screen.getByText('auth.create_account', { selector: 'button' }) as HTMLButtonElement;
    expect(submit.disabled).toBe(true);
  });

  it('enables the submit button when passwords match and are long enough', () => {
    render(<RegisterPage onSwitchToLogin={() => {}} />);
    fillBaseFields();
    fireEvent.change(screen.getByPlaceholderText('auth.min_chars'), {
      target: { value: 'longenough1!' },
    });
    fireEvent.change(screen.getAllByPlaceholderText('auth.confirm_password')[0], {
      target: { value: 'longenough1!' },
    });
    const submit = screen.getByText('auth.create_account', { selector: 'button' }) as HTMLButtonElement;
    expect(submit.disabled).toBe(false);
  });

  it('shows the weak-strength label for a single-class short password', () => {
    render(<RegisterPage onSwitchToLogin={() => {}} />);
    fireEvent.change(screen.getByPlaceholderText('auth.min_chars'), {
      target: { value: 'abc' },
    });
    expect(screen.getByText('Weak')).toBeTruthy();
  });
});

describe('ResetPasswordPage validation', () => {
  it('shows password_min_8 when the new password is shorter than 8', async () => {
    const { container } = render(<ResetPasswordPage token="t" onBack={() => {}} />);
    const inputs = screen.getAllByPlaceholderText('form.placeholder.password_dots') as HTMLInputElement[];
    fireEvent.change(inputs[0], { target: { value: 'abc' } });
    fireEvent.change(inputs[1], { target: { value: 'abc' } });
    const form = container.querySelector('form') as HTMLFormElement;
    fireEvent.submit(form);

    await waitFor(() => {
      expect(screen.getByText('auth.password_min_8')).toBeTruthy();
    });
    expect(mockResetPassword).not.toHaveBeenCalled();
  });

  it('shows passwords_no_match when the two passwords differ', async () => {
    const { container } = render(<ResetPasswordPage token="t" onBack={() => {}} />);
    const inputs = screen.getAllByPlaceholderText('form.placeholder.password_dots') as HTMLInputElement[];
    fireEvent.change(inputs[0], { target: { value: 'longenough1' } });
    fireEvent.change(inputs[1], { target: { value: 'differentone1' } });
    const form = container.querySelector('form') as HTMLFormElement;
    fireEvent.submit(form);

    await waitFor(() => {
      expect(screen.getByText('auth.passwords_no_match')).toBeTruthy();
    });
    expect(mockResetPassword).not.toHaveBeenCalled();
  });

  it('calls api.auth.resetPassword when both passwords match and are long enough', async () => {
    mockResetPassword.mockResolvedValueOnce({ ok: true });
    const { container } = render(<ResetPasswordPage token="reset-token" onBack={() => {}} />);
    const inputs = screen.getAllByPlaceholderText('form.placeholder.password_dots') as HTMLInputElement[];

    // Re-query inputs[1] after each fireEvent so we always point at the
    // current live DOM node (React re-mounts the tree on state updates and
    // an early stale reference would silently no-op the change event).
    fireEvent.change(inputs[0], { target: { value: 'longenough1' } });
    const refreshedInputs = screen.getAllByPlaceholderText('form.placeholder.password_dots') as HTMLInputElement[];
    fireEvent.change(refreshedInputs[1], { target: { value: 'longenough1' } });
    expect(refreshedInputs[0].value).toBe('longenough1');
    expect(refreshedInputs[1].value).toBe('longenough1');

    const form = container.querySelector('form') as HTMLFormElement;
    fireEvent.submit(form);

    await waitFor(() => {
      expect(mockResetPassword).toHaveBeenCalled();
    });
    expect(mockResetPassword.mock.calls[0][0]).toEqual({
      token: 'reset-token',
      password: 'longenough1',
    });
  });
});
