import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import { translations } from '@/lib/translations';

// Derive English fallback for keys that aren't explicitly translated.
// Mirrors the smart fallback in LanguageContext.tsx so unit tests behave the
// same way the app does when keys are missing.
function deriveFallback(key: string): string {
  const last = key.split('.').pop() ?? key;
  return last.replace(/_/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase());
}

// Test t() mimics the real LanguageContext: look up the key, return the
// English translation, and fall back to a derived title-cased string.
// Without this, the DOM contains raw translation keys (e.g.
// "admin.settings.platform_config") and text-based assertions fail.
function testTranslate(key: string): string {
  const entry = translations[key];
  if (entry) return entry.en || deriveFallback(key);
  return deriveFallback(key);
}

const { mockUseLanguage, mockApi, mockShowToast, mockToastOverlay } = vi.hoisted(() => ({
  mockUseLanguage: vi.fn(),
  mockApi: {
    admin: { getSettings: vi.fn(), updateSettings: vi.fn(), getUsers: vi.fn(), changeUserRole: vi.fn(), updatePricingTier: vi.fn() },
    payments: { getTiers: vi.fn() },
  },
  mockShowToast: vi.fn(),
  mockToastOverlay: null,
}));

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: mockUseLanguage,
}));

vi.mock('@/lib/apiService', () => ({
  api: mockApi,
}));

vi.mock('@/hooks/useToast', () => ({
  useToast: () => ({ showToast: mockShowToast, ToastOverlay: mockToastOverlay }),
}));

import AdminSettings from '@/components/admin/settings/AdminSettings';

describe('AdminSettings', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockUseLanguage.mockReturnValue({ t: testTranslate });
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
