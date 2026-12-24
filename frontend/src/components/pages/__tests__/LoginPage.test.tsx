import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';

const { mockCompleteLogin, mockSocialLogin, mockApiTwoFactor, mockPasskeys, mockAuthLogin } = vi.hoisted(() => ({
  mockCompleteLogin: vi.fn(),
  mockSocialLogin: vi.fn(),
  mockApiTwoFactor: { authenticate: vi.fn() },
  mockPasskeys: { loginBegin: vi.fn(), loginFinish: vi.fn() },
  mockAuthLogin: vi.fn(),
}));

vi.mock('@/lib/AuthContext', () => ({
  useAuth: () => ({
    completeLogin: mockCompleteLogin,
    socialLogin: mockSocialLogin,
  }),
}));

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({
    t: (key: string) => key,
  }),
}));

vi.mock('@/lib/api', () => ({
  API_URL: 'http://localhost:8080/api',
  api: {
    auth: { login: (...args: unknown[]) => mockAuthLogin(...args) },
    twoFactor: mockApiTwoFactor,
    passkeys: mockPasskeys,
  },
}));

vi.mock('motion/react', () => ({
  motion: {
    div: (props: Record<string, unknown>) => {
      const { initial, animate, ...rest } = props;
      return <div {...rest} />;
    },
  },
}));

import LoginPage from '@/components/pages/LoginPage';

describe('LoginPage', () => {
  const onSwitchToRegister = vi.fn();
  const onForgotPassword = vi.fn();

  beforeEach(() => {
    vi.clearAllMocks();
  });

  // ─── Rendering ───

  it('should render login form with email and password fields', () => {
    render(<LoginPage onSwitchToRegister={onSwitchToRegister} />);

    expect(screen.getByPlaceholderText('form.placeholder.email')).toBeTruthy();
    expect(screen.getByPlaceholderText('form.placeholder.password_dots')).toBeTruthy();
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
    const session = { email: 'test@test.com', token: 'jwt', refreshToken: 'refresh' };
    mockAuthLogin.mockResolvedValue(session);

    render(<LoginPage onSwitchToRegister={onSwitchToRegister} />);

    fireEvent.change(screen.getByPlaceholderText('form.placeholder.email'), {
      target: { value: '  Test@Test.COM  ' },
    });
    fireEvent.change(screen.getByPlaceholderText('form.placeholder.password_dots'), {
      target: { value: 'password123' },
    });
    fireEvent.click(screen.getByText('auth.sign_in'));

    await waitFor(() => {
      expect(mockCompleteLogin).toHaveBeenCalledWith(session);
      expect(mockAuthLogin).toHaveBeenCalledOnce();
      expect(mockAuthLogin).toHaveBeenCalledWith({
        email: 'test@test.com',
        password: 'password123',
      });
    });
  });

  // ─── 2FA Flow ───

  it('should show 2FA input when requires2fa is true', async () => {
    mockAuthLogin.mockResolvedValue({ requires2fa: true, pendingAuthToken: 'pending', email: 'test@test.com' });

    render(<LoginPage onSwitchToRegister={onSwitchToRegister} />);

    fireEvent.change(screen.getByPlaceholderText('form.placeholder.email'), { target: { value: 'test@test.com' } });
    fireEvent.change(screen.getByPlaceholderText('form.placeholder.password_dots'), { target: { value: 'password123' } });
    fireEvent.click(screen.getByText('auth.sign_in'));

    await waitFor(() => {
      expect(screen.getByText('auth.2fa_title')).toBeTruthy();
      expect(screen.getByPlaceholderText('form.placeholder.code_6_digits')).toBeTruthy();
    });
  });

  it('starts a session only after the second factor and keeps the refresh token', async () => {
    mockAuthLogin.mockResolvedValue({ requires2fa: true, pendingAuthToken: 'pending' });
    const session = { email: 'test@test.com', token: 'jwt', refreshToken: 'refresh' };
    mockApiTwoFactor.authenticate.mockResolvedValue(session);
    render(<LoginPage onSwitchToRegister={onSwitchToRegister} />);
    fireEvent.change(screen.getByPlaceholderText('form.placeholder.email'), { target: { value: session.email } });
    fireEvent.change(screen.getByPlaceholderText('form.placeholder.password_dots'), { target: { value: 'password123' } });
    fireEvent.click(screen.getByText('auth.sign_in'));

    const code = await screen.findByPlaceholderText('form.placeholder.code_6_digits');
    expect(mockCompleteLogin).not.toHaveBeenCalled();
    fireEvent.change(code, { target: { value: '123456' } });
    fireEvent.click(screen.getByText('auth.2fa_verify'));

    await waitFor(() => expect(mockCompleteLogin).toHaveBeenCalledWith(session));
    expect(mockApiTwoFactor.authenticate).toHaveBeenCalledWith({ pendingAuthToken: 'pending', code: '123456' });
    expect(mockAuthLogin).toHaveBeenCalledOnce();
  });

  it('should have verify button disabled until 6 digits entered', async () => {
    mockAuthLogin.mockResolvedValue({ requires2fa: true, pendingAuthToken: 'pending', email: 'test@test.com' });

    render(<LoginPage onSwitchToRegister={onSwitchToRegister} />);

    fireEvent.change(screen.getByPlaceholderText('form.placeholder.email'), { target: { value: 'test@test.com' } });
    fireEvent.change(screen.getByPlaceholderText('form.placeholder.password_dots'), { target: { value: 'password123' } });
    fireEvent.click(screen.getByText('auth.sign_in'));

    await waitFor(() => screen.getByText('auth.2fa_verify'));
    expect(screen.getByText('auth.2fa_verify')).toBeDisabled();
  });

  it('should go back from 2FA to login', async () => {
    mockAuthLogin.mockResolvedValue({ requires2fa: true, pendingAuthToken: 'pending', email: 'test@test.com' });

    render(<LoginPage onSwitchToRegister={onSwitchToRegister} />);

    fireEvent.change(screen.getByPlaceholderText('form.placeholder.email'), { target: { value: 'test@test.com' } });
    fireEvent.change(screen.getByPlaceholderText('form.placeholder.password_dots'), { target: { value: 'password123' } });
    fireEvent.click(screen.getByText('auth.sign_in'));

    await waitFor(() => screen.getByText('auth.2fa_back'));
    fireEvent.click(screen.getByText('auth.2fa_back'));

    await waitFor(() => {
      expect(screen.getByText('auth.welcome_back')).toBeTruthy();
    });
  });

  // ─── Error Handling ───

  it('should show error on failed login', async () => {
    mockAuthLogin.mockRejectedValue(new Error('Invalid credentials'));

    render(<LoginPage onSwitchToRegister={onSwitchToRegister} />);

    fireEvent.change(screen.getByPlaceholderText('form.placeholder.email'), { target: { value: 'bad@test.com' } });
    fireEvent.change(screen.getByPlaceholderText('form.placeholder.password_dots'), { target: { value: 'wrong' } });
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
