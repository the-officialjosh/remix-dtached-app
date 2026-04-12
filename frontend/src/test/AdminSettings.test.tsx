import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';

const { mockUseLanguage, mockApi, mockShowToast, mockToastOverlay } = vi.hoisted(() => ({
  mockUseLanguage: vi.fn(),
  mockApi: {
    admin: { getSettings: vi.fn(), updateSettings: vi.fn(), getUsers: vi.fn(), changeUserRole: vi.fn(), updatePricingTier: vi.fn() },
    payments: { getTiers: vi.fn() },
  },
  mockShowToast: vi.fn(),
  mockToastOverlay: null,
}));

vi.mock('../lib/LanguageContext', () => ({
  useLanguage: mockUseLanguage,
}));

vi.mock('../lib/apiService', () => ({
  api: mockApi,
}));

vi.mock('../hooks/useToast', () => ({
  useToast: () => ({ showToast: mockShowToast, ToastOverlay: mockToastOverlay }),
}));

import AdminSettings from '../components/admin/AdminSettings';

describe('AdminSettings', () => {
  beforeEach(() => {
    vi.clearAllMocks();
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

  it('should render platform configuration section', async () => {
    render(<AdminSettings />);
    await waitFor(() => {
      expect(screen.getByText('Platform Configuration')).toBeTruthy();
    });
  });

  it('should render registration controls section', async () => {
    render(<AdminSettings />);
    await waitFor(() => {
      expect(screen.getByText('Registration & Access')).toBeTruthy();
    });
  });

  it('should render feature visibility section', async () => {
    render(<AdminSettings />);
    await waitFor(() => {
      expect(screen.getByText('Feature Visibility')).toBeTruthy();
    });
  });

  it('should render admin invite section', async () => {
    render(<AdminSettings />);
    await waitFor(() => {
      expect(screen.getByText('Invite Admin / Staff')).toBeTruthy();
    });
  });

  it('should render system status section', async () => {
    render(<AdminSettings />);
    await waitFor(() => {
      expect(screen.getByText('System Status')).toBeTruthy();
    });
  });

  it('should show Stripe as not configured when no tiers', async () => {
    render(<AdminSettings />);
    await waitFor(() => {
      expect(screen.getByText('Not Configured')).toBeTruthy();
    });
  });

  it('should show Stripe as connected when tiers exist', async () => {
    mockApi.payments.getTiers.mockResolvedValue([{ id: 1, name: 'PLAYER_CARD', priceCents: 5000 }]);
    render(<AdminSettings />);
    await waitFor(() => {
      expect(screen.getByText('Connected')).toBeTruthy();
    });
  });
});
