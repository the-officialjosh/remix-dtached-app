import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';

const { mockUseAuth, mockUseLanguage, mockApi, mockShowToast, mockToastOverlay } = vi.hoisted(() => ({
  mockUseAuth: vi.fn(),
  mockUseLanguage: vi.fn(),
  mockApi: {
    admin: { getSettings: vi.fn(), updateSettings: vi.fn(), getUsers: vi.fn(), changeUserRole: vi.fn(), updatePricingTier: vi.fn() },
    payments: { getTiers: vi.fn() },
    profile: { update: vi.fn() },
  },
  mockShowToast: vi.fn(),
  mockToastOverlay: null,
}));

vi.mock('../lib/AuthContext', () => ({
  useAuth: mockUseAuth,
}));

vi.mock('../lib/LanguageContext', () => ({
  useLanguage: mockUseLanguage,
}));

vi.mock('../lib/apiService', () => ({
  api: mockApi,
}));

vi.mock('../components/shared/SecuritySettings', () => ({
  default: () => <div data-testid="security-settings">SecuritySettings</div>,
}));

vi.mock('../hooks/useToast', () => ({
  useToast: () => ({ showToast: mockShowToast, ToastOverlay: mockToastOverlay }),
}));

import AdminSettings from '../components/admin/AdminSettings';

describe('AdminSettings', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockUseAuth.mockReturnValue({
      user: { firstName: 'Admin', lastName: 'User', email: 'admin@test.com', role: 'ADMIN' },
      token: 'test-token',
      refreshUser: vi.fn(),
      changePassword: vi.fn(),
    });
    mockUseLanguage.mockReturnValue({ t: (key: string) => key });
    mockApi.admin.getSettings.mockResolvedValue({});
    mockApi.payments.getTiers.mockResolvedValue([]);
  });

  it('should render platform settings header', async () => {
    render(<AdminSettings />);
    await waitFor(() => {
      expect(screen.getByText('Platform Settings')).toBeTruthy();
    });
  });

  it('should render My Account section with profile fields', async () => {
    render(<AdminSettings />);
    await waitFor(() => {
      expect(screen.getByText('My Account')).toBeTruthy();
      expect(screen.getByPlaceholderText('First name')).toBeTruthy();
      expect(screen.getByPlaceholderText('Last name')).toBeTruthy();
    });
  });

  it('should populate profile form from user data', async () => {
    render(<AdminSettings />);
    await waitFor(() => {
      const firstNameInput = screen.getByPlaceholderText('First name') as HTMLInputElement;
      expect(firstNameInput.value).toBe('Admin');
    });
  });

  it('should render SecuritySettings component', async () => {
    render(<AdminSettings />);
    await waitFor(() => {
      expect(screen.getByTestId('security-settings')).toBeTruthy();
    });
  });

  it('should render platform configuration section on settings tab', async () => {
    render(<AdminSettings />);
    await waitFor(() => screen.getByText('admin.settings.tab_settings'));
    fireEvent.click(screen.getByText('admin.settings.tab_settings'));
    await waitFor(() => {
      expect(screen.getByText('Platform Configuration')).toBeTruthy();
    });
  });

  it('should render registration controls section on settings tab', async () => {
    render(<AdminSettings />);
    await waitFor(() => screen.getByText('admin.settings.tab_settings'));
    fireEvent.click(screen.getByText('admin.settings.tab_settings'));
    await waitFor(() => {
      expect(screen.getByText('Registration & Access')).toBeTruthy();
    });
  });

  it('should render feature visibility section on settings tab', async () => {
    render(<AdminSettings />);
    await waitFor(() => screen.getByText('admin.settings.tab_settings'));
    fireEvent.click(screen.getByText('admin.settings.tab_settings'));
    await waitFor(() => {
      expect(screen.getByText('Feature Visibility')).toBeTruthy();
    });
  });

  it('should render admin invite section on settings tab', async () => {
    render(<AdminSettings />);
    await waitFor(() => screen.getByText('admin.settings.tab_settings'));
    fireEvent.click(screen.getByText('admin.settings.tab_settings'));
    await waitFor(() => {
      expect(screen.getByText('Invite Admin / Staff')).toBeTruthy();
    });
  });

  it('should render system status section on settings tab', async () => {
    render(<AdminSettings />);
    await waitFor(() => screen.getByText('admin.settings.tab_settings'));
    fireEvent.click(screen.getByText('admin.settings.tab_settings'));
    await waitFor(() => {
      expect(screen.getByText('System Status')).toBeTruthy();
    });
  });

  it('should show Stripe as not configured when no tiers', async () => {
    render(<AdminSettings />);
    await waitFor(() => screen.getByText('admin.settings.tab_settings'));
    fireEvent.click(screen.getByText('admin.settings.tab_settings'));
    await waitFor(() => {
      expect(screen.getByText('Not Configured')).toBeTruthy();
    });
  });

  it('should show Stripe as connected when tiers exist', async () => {
    mockApi.payments.getTiers.mockResolvedValue([{ id: 1, name: 'PLAYER_CARD', priceCents: 5000 }]);
    render(<AdminSettings />);
    await waitFor(() => screen.getByText('admin.settings.tab_settings'));
    fireEvent.click(screen.getByText('admin.settings.tab_settings'));
    await waitFor(() => {
      expect(screen.getByText('Connected')).toBeTruthy();
    });
  });

  it('should save profile on button click', async () => {
    const mockRefresh = vi.fn();
    mockUseAuth.mockReturnValue({
      user: { firstName: 'Admin', lastName: 'User', email: 'admin@test.com', role: 'ADMIN' },
      token: 'test-token',
      refreshUser: mockRefresh,
      changePassword: vi.fn(),
    });
    mockApi.profile.update.mockResolvedValue({});

    render(<AdminSettings />);

    await waitFor(() => screen.getByText('Save Profile'));
    fireEvent.click(screen.getByText('Save Profile'));

    await waitFor(() => {
      expect(mockApi.profile.update).toHaveBeenCalledWith({ firstName: 'Admin', lastName: 'User' });
    });
  });
});
