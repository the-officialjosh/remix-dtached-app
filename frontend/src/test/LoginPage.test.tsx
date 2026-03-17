import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';

const { mockLogin, mockSocialLogin, mockApiTwoFactor, mockPasskeys } = vi.hoisted(() => ({
  mockLogin: vi.fn(),
  mockSocialLogin: vi.fn(),
  mockApiTwoFactor: { authenticate: vi.fn() },
  mockPasskeys: { loginBegin: vi.fn(), loginFinish: vi.fn() },
}));

vi.mock('../lib/AuthContext', () => ({
  useAuth: () => ({
    login: mockLogin,
    socialLogin: mockSocialLogin,
  }),
}));

vi.mock('../lib/LanguageContext', () => ({
  useLanguage: () => ({
    t: (key: string) => key,
  }),
}));

vi.mock('../lib/apiService', () => ({
  api: {
    twoFactor: mockApiTwoFactor,
    passkeys: mockPasskeys,
  },
}));

vi.mock('../lib/api', () => ({
  API_URL: 'http://localhost:8080/api',
}));

vi.mock('motion/react', () => ({
  motion: {
    div: (props: Record<string, unknown>) => {
      const { initial, animate, ...rest } = props;
      return <div {...rest} />;
    },
  },
}));

import LoginPage from '../components/pages/LoginPage';

describe('LoginPage', () => {
  const onSwitchToRegister = vi.fn();
  const onForgotPassword = vi.fn();

  beforeEach(() => {
    vi.clearAllMocks();
    global.fetch = vi.fn();
  });

  // ─── Rendering ───

  it('should render login form with email and password fields', () => {
    render(<LoginPage onSwitchToRegister={onSwitchToRegister} />);

    expect(screen.getByPlaceholderText('your@email.com')).toBeTruthy();
    expect(screen.getByPlaceholderText('••••••')).toBeTruthy();
    expect(screen.getByText('auth.sign_in')).toBeTruthy();
  });

  it('should render welcome heading', () => {
    render(<LoginPage onSwitchToRegister={onSwitchToRegister} />);
    expect(screen.getByText('auth.welcome_back')).toBeTruthy();
    expect(screen.getByText('auth.sign_in_subtitle')).toBeTruthy();
  });

  it('should render Google login button', () => {
    render(<LoginPage onSwitchToRegister={onSwitchToRegister} />);
    expect(screen.getByText('auth.google_signin')).toBeTruthy();
  });

  it('should render register link', () => {
    render(<LoginPage onSwitchToRegister={onSwitchToRegister} />);
    expect(screen.getByText('auth.no_account')).toBeTruthy();
  });

  it('should render forgot password when callback provided', () => {
    render(<LoginPage onSwitchToRegister={onSwitchToRegister} onForgotPassword={onForgotPassword} />);
    expect(screen.getByText('auth.forgot_password')).toBeTruthy();
  });

  it('should not render forgot password when callback not provided', () => {
    render(<LoginPage onSwitchToRegister={onSwitchToRegister} />);
    expect(screen.queryByText('auth.forgot_password')).toBeNull();
  });

  // ─── Interactions ───

  it('should call onSwitchToRegister when register link clicked', () => {
    render(<LoginPage onSwitchToRegister={onSwitchToRegister} />);
    fireEvent.click(screen.getByText('auth.no_account'));
    expect(onSwitchToRegister).toHaveBeenCalledOnce();
  });

  it('should call onForgotPassword when forgot password clicked', () => {
    render(<LoginPage onSwitchToRegister={onSwitchToRegister} onForgotPassword={onForgotPassword} />);
    fireEvent.click(screen.getByText('auth.forgot_password'));
    expect(onForgotPassword).toHaveBeenCalledOnce();
  });

  it('should submit login form with trimmed lowercase email', async () => {
    const mockFetch = vi.fn().mockResolvedValue({
      ok: true,
      json: () => Promise.resolve({ token: 'jwt', requires2fa: false }),
    });
    global.fetch = mockFetch;
    mockLogin.mockResolvedValue(undefined);

    render(<LoginPage onSwitchToRegister={onSwitchToRegister} />);

    fireEvent.change(screen.getByPlaceholderText('your@email.com'), {
      target: { value: '  Test@Test.COM  ' },
    });
    fireEvent.change(screen.getByPlaceholderText('••••••'), {
      target: { value: 'password123' },
    });
    fireEvent.click(screen.getByText('auth.sign_in'));

    await waitFor(() => {
      expect(mockFetch).toHaveBeenCalledWith(
        'http://localhost:8080/api/auth/login',
        expect.objectContaining({
          method: 'POST',
          body: JSON.stringify({ email: 'test@test.com', password: 'password123' }),
        })
      );
    });
  });

  // ─── 2FA Flow ───

  it('should show 2FA input when requires2fa is true', async () => {
    global.fetch = vi.fn().mockResolvedValue({
      ok: true,
      json: () => Promise.resolve({ requires2fa: true, email: 'test@test.com' }),
    });

    render(<LoginPage onSwitchToRegister={onSwitchToRegister} />);

    fireEvent.change(screen.getByPlaceholderText('your@email.com'), { target: { value: 'test@test.com' } });
    fireEvent.change(screen.getByPlaceholderText('••••••'), { target: { value: 'password123' } });
    fireEvent.click(screen.getByText('auth.sign_in'));

    await waitFor(() => {
      expect(screen.getByText('auth.2fa_title')).toBeTruthy();
      expect(screen.getByPlaceholderText('000000')).toBeTruthy();
    });
  });

  it('should have verify button disabled until 6 digits entered', async () => {
    global.fetch = vi.fn().mockResolvedValue({
      ok: true,
      json: () => Promise.resolve({ requires2fa: true, email: 'test@test.com' }),
    });

    render(<LoginPage onSwitchToRegister={onSwitchToRegister} />);

    fireEvent.change(screen.getByPlaceholderText('your@email.com'), { target: { value: 'test@test.com' } });
    fireEvent.change(screen.getByPlaceholderText('••••••'), { target: { value: 'password123' } });
    fireEvent.click(screen.getByText('auth.sign_in'));

    await waitFor(() => screen.getByText('auth.2fa_verify'));
    expect(screen.getByText('auth.2fa_verify')).toBeDisabled();
  });

  it('should go back from 2FA to login', async () => {
    global.fetch = vi.fn().mockResolvedValue({
      ok: true,
      json: () => Promise.resolve({ requires2fa: true, email: 'test@test.com' }),
    });

    render(<LoginPage onSwitchToRegister={onSwitchToRegister} />);

    fireEvent.change(screen.getByPlaceholderText('your@email.com'), { target: { value: 'test@test.com' } });
    fireEvent.change(screen.getByPlaceholderText('••••••'), { target: { value: 'password123' } });
    fireEvent.click(screen.getByText('auth.sign_in'));

    await waitFor(() => screen.getByText('auth.2fa_back'));
    fireEvent.click(screen.getByText('auth.2fa_back'));

    await waitFor(() => {
      expect(screen.getByText('auth.welcome_back')).toBeTruthy();
    });
  });

  // ─── Error Handling ───

  it('should show error on failed login', async () => {
    global.fetch = vi.fn().mockResolvedValue({
      ok: false,
      json: () => Promise.resolve({ message: 'Invalid credentials' }),
    });

    render(<LoginPage onSwitchToRegister={onSwitchToRegister} />);

    fireEvent.change(screen.getByPlaceholderText('your@email.com'), { target: { value: 'bad@test.com' } });
    fireEvent.change(screen.getByPlaceholderText('••••••'), { target: { value: 'wrong' } });
    fireEvent.click(screen.getByText('auth.sign_in'));

    await waitFor(() => {
      expect(screen.getByText('Invalid credentials')).toBeTruthy();
    });
  });

  it('should call socialLogin on Google button click', async () => {
    mockSocialLogin.mockResolvedValue(undefined);
    render(<LoginPage onSwitchToRegister={onSwitchToRegister} />);

    fireEvent.click(screen.getByText('auth.google_signin'));

    await waitFor(() => {
      expect(mockSocialLogin).toHaveBeenCalledWith('google');
    });
  });
});
