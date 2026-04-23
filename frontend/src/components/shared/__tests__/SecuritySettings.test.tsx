import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';

// Use vi.hoisted to define mocks that will be available during vi.mock hoisting
const { mockTwoFactor, mockPasskeys } = vi.hoisted(() => ({
  mockTwoFactor: {
    status: vi.fn(),
    setup: vi.fn(),
    verify: vi.fn(),
    disable: vi.fn(),
  },
  mockPasskeys: {
    list: vi.fn(),
    registerBegin: vi.fn(),
    registerFinish: vi.fn(),
    delete: vi.fn(),
  },
}));

vi.mock('@/lib/api', () => ({
  api: {
    twoFactor: mockTwoFactor,
    passkeys: mockPasskeys,
  },
}));

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({
    t: (key: string) => key,
  }),
}));

vi.mock('@/lib/AuthContext', () => ({
  useAuth: () => ({
    logout: vi.fn(),
  }),
}));

vi.mock('motion/react', () => ({
  motion: {
    div: (props: any) => {
      const { initial, animate, ...rest } = props;
      return <div {...rest} />;
    },
  },
}));

import SecuritySettings from '@/components/shared/SecuritySettings';

describe('SecuritySettings', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  // ─── Loading State ───

  it('should show loading spinner initially', async () => {
    mockTwoFactor.status.mockReturnValue(new Promise(() => {}));
    mockPasskeys.list.mockReturnValue(new Promise(() => {}));

    const { container } = render(<SecuritySettings />);

    const spinner = container.querySelector('.animate-spin');
    expect(spinner).toBeTruthy();
  });

  // ─── 2FA Disabled State ───

  it('should show setup button when 2FA is disabled', async () => {
    mockTwoFactor.status.mockResolvedValue({ enabled: false });
    mockPasskeys.list.mockResolvedValue([]);

    render(<SecuritySettings />);

    await waitFor(() => {
      expect(screen.getByText('Set Up 2FA')).toBeTruthy();
    });
  });

  it('should show DISABLED badge when 2FA is off', async () => {
    mockTwoFactor.status.mockResolvedValue({ enabled: false });
    mockPasskeys.list.mockResolvedValue([]);

    render(<SecuritySettings />);

    await waitFor(() => {
      expect(screen.getByText('DISABLED')).toBeTruthy();
    });
  });

  // ─── 2FA Enabled State ───

  it('should show disable button when 2FA is enabled', async () => {
    mockTwoFactor.status.mockResolvedValue({ enabled: true });
    mockPasskeys.list.mockResolvedValue([]);

    render(<SecuritySettings />);

    await waitFor(() => {
      expect(screen.getByText('Disable 2FA')).toBeTruthy();
    });
  });

  it('should show ENABLED badge when 2FA is on', async () => {
    mockTwoFactor.status.mockResolvedValue({ enabled: true });
    mockPasskeys.list.mockResolvedValue([]);

    render(<SecuritySettings />);

    await waitFor(() => {
      expect(screen.getByText('ENABLED')).toBeTruthy();
    });
  });

  // ─── 2FA Setup Flow ───

  it('should show QR code after clicking setup', async () => {
    mockTwoFactor.status.mockResolvedValue({ enabled: false });
    mockPasskeys.list.mockResolvedValue([]);
    mockTwoFactor.setup.mockResolvedValue({
      secret: 'ABCDEFGHIJ',
      qrCode: 'data:image/png;base64,iVBORw0KGgo=',
    });

    render(<SecuritySettings />);

    await waitFor(() => screen.getByText('Set Up 2FA'));
    fireEvent.click(screen.getByText('Set Up 2FA'));

    await waitFor(() => {
      expect(screen.getByText(/ABCDEFGHIJ/)).toBeTruthy();
      expect(screen.getByAltText('QR Code')).toBeTruthy();
    });
  });

  it('should show verify button disabled until 6 digits entered', async () => {
    mockTwoFactor.status.mockResolvedValue({ enabled: false });
    mockPasskeys.list.mockResolvedValue([]);
    mockTwoFactor.setup.mockResolvedValue({
      secret: 'TESTKEY',
      qrCode: 'data:image/png;base64,test',
    });

    render(<SecuritySettings />);

    await waitFor(() => screen.getByText('Set Up 2FA'));
    fireEvent.click(screen.getByText('Set Up 2FA'));

    await waitFor(() => {
      const verifyBtn = screen.getByText('Verify & Enable');
      expect(verifyBtn).toBeTruthy();
      expect(verifyBtn).toBeDisabled();
    });
  });

  it('should enable 2FA after successful verification', async () => {
    mockTwoFactor.status.mockResolvedValue({ enabled: false });
    mockPasskeys.list.mockResolvedValue([]);
    mockTwoFactor.setup.mockResolvedValue({ secret: 'TESTKEY', qrCode: null });
    mockTwoFactor.verify.mockResolvedValue({ success: true });

    render(<SecuritySettings />);

    await waitFor(() => screen.getByText('Set Up 2FA'));
    fireEvent.click(screen.getByText('Set Up 2FA'));

    await waitFor(() => screen.getByPlaceholderText('form.placeholder.code_6_digits_label'));
    fireEvent.change(screen.getByPlaceholderText('form.placeholder.code_6_digits_label'), { target: { value: '123456' } });
    fireEvent.click(screen.getByText('Verify & Enable'));

    await waitFor(() => {
      expect(screen.getByText('2FA enabled successfully!')).toBeTruthy();
    });
  });

  it('should show error on invalid verification code', async () => {
    mockTwoFactor.status.mockResolvedValue({ enabled: false });
    mockPasskeys.list.mockResolvedValue([]);
    mockTwoFactor.setup.mockResolvedValue({ secret: 'KEY', qrCode: null });
    mockTwoFactor.verify.mockResolvedValue({ success: false });

    render(<SecuritySettings />);

    await waitFor(() => screen.getByText('Set Up 2FA'));
    fireEvent.click(screen.getByText('Set Up 2FA'));

    await waitFor(() => screen.getByPlaceholderText('form.placeholder.code_6_digits_label'));
    fireEvent.change(screen.getByPlaceholderText('form.placeholder.code_6_digits_label'), { target: { value: '999999' } });
    fireEvent.click(screen.getByText('Verify & Enable'));

    await waitFor(() => {
      expect(screen.getByText('Invalid code. Try again.')).toBeTruthy();
    });
  });

  // ─── 2FA Disable Flow ───

  it('should disable 2FA successfully', async () => {
    mockTwoFactor.status.mockResolvedValue({ enabled: true });
    mockPasskeys.list.mockResolvedValue([]);
    mockTwoFactor.disable.mockResolvedValue({});

    render(<SecuritySettings />);

    await waitFor(() => screen.getByText('Disable 2FA'));
    fireEvent.click(screen.getByText('Disable 2FA'));

    await waitFor(() => {
      expect(screen.getByText('2FA disabled')).toBeTruthy();
    });
  });

  // ─── Passkeys ───

  it('should show empty passkeys message', async () => {
    mockTwoFactor.status.mockResolvedValue({ enabled: false });
    mockPasskeys.list.mockResolvedValue([]);

    render(<SecuritySettings />);

    await waitFor(() => {
      expect(screen.getByText('No passkeys registered. Add one for faster sign-in.')).toBeTruthy();
    });
  });

  it('should display registered passkeys', async () => {
    mockTwoFactor.status.mockResolvedValue({ enabled: false });
    mockPasskeys.list.mockResolvedValue([
      { id: 1, displayName: 'MacBook Passkey', createdAt: '2026-03-01T00:00:00' },
      { id: 2, displayName: 'iPhone Passkey', createdAt: '2026-03-10T00:00:00' },
    ]);

    render(<SecuritySettings />);

    await waitFor(() => {
      expect(screen.getByText('MacBook Passkey')).toBeTruthy();
      expect(screen.getByText('iPhone Passkey')).toBeTruthy();
    });
  });

  it('should delete passkey when trash icon clicked', async () => {
    mockTwoFactor.status.mockResolvedValue({ enabled: false });
    mockPasskeys.list.mockResolvedValue([
      { id: 1, displayName: 'My Passkey', createdAt: '2026-03-01T00:00:00' },
    ]);
    mockPasskeys.delete.mockResolvedValue({});

    const { container } = render(<SecuritySettings />);

    await waitFor(() => screen.getByText('My Passkey'));

    const deleteBtn = Array.from(container.querySelectorAll('button')).find(btn =>
      btn.className.includes('hover:text-red')
    );
    expect(deleteBtn).toBeTruthy();
    fireEvent.click(deleteBtn!);

    await waitFor(() => {
      expect(mockPasskeys.delete).toHaveBeenCalledWith(1);
      expect(screen.getByText('Passkey removed')).toBeTruthy();
    });
  });

  // ─── Section Headers ───

  it('should render both section headers', async () => {
    mockTwoFactor.status.mockResolvedValue({ enabled: false });
    mockPasskeys.list.mockResolvedValue([]);

    render(<SecuritySettings />);

    await waitFor(() => {
      expect(screen.getByText('Two-Factor Authentication')).toBeTruthy();
      expect(screen.getByText('Passkeys')).toBeTruthy();
    });
  });

  it('should show Add Passkey button', async () => {
    mockTwoFactor.status.mockResolvedValue({ enabled: false });
    mockPasskeys.list.mockResolvedValue([]);

    render(<SecuritySettings />);

    await waitFor(() => {
      expect(screen.getByText('Add Passkey')).toBeTruthy();
    });
  });

  // ─── Error Handling ───

  it('should handle API errors gracefully', async () => {
    mockTwoFactor.status.mockRejectedValue(new Error('Network error'));
    mockPasskeys.list.mockRejectedValue(new Error('Network error'));

    render(<SecuritySettings />);

    await waitFor(() => {
      expect(screen.getByText('Two-Factor Authentication')).toBeTruthy();
    });
  });

  it('should show error when setup fails', async () => {
    mockTwoFactor.status.mockResolvedValue({ enabled: false });
    mockPasskeys.list.mockResolvedValue([]);
    mockTwoFactor.setup.mockRejectedValue(new Error('Server error'));

    render(<SecuritySettings />);

    await waitFor(() => screen.getByText('Set Up 2FA'));
    fireEvent.click(screen.getByText('Set Up 2FA'));

    await waitFor(() => {
      expect(screen.getByText('Failed to setup 2FA')).toBeTruthy();
    });
  });

  // ─── TOTP Input Validation ───

  it('should only accept digits in TOTP input', async () => {
    mockTwoFactor.status.mockResolvedValue({ enabled: false });
    mockPasskeys.list.mockResolvedValue([]);
    mockTwoFactor.setup.mockResolvedValue({ secret: 'KEY', qrCode: null });

    render(<SecuritySettings />);

    await waitFor(() => screen.getByText('Set Up 2FA'));
    fireEvent.click(screen.getByText('Set Up 2FA'));

    await waitFor(() => screen.getByPlaceholderText('form.placeholder.code_6_digits_label'));
    const input = screen.getByPlaceholderText('form.placeholder.code_6_digits_label') as HTMLInputElement;

    fireEvent.change(input, { target: { value: 'abc123' } });
    expect(input.value).toBe('123');
  });
});
