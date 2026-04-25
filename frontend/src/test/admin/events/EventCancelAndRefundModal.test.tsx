import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { translations } from '@/lib/translations';

function testTranslate(key: string): string {
  const entry = translations[key];
  if (entry) return entry.en || key;
  const last = key.split('.').pop() ?? key;
  return last.replace(/_/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase());
}

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: testTranslate }),
}));

const cancelEventAndRefundMock = vi.fn();
vi.mock('@/lib/api', async (importOriginal) => {
  const mod = await importOriginal<typeof import('@/lib/api')>();
  return {
    ...mod,
    api: {
      ...mod.api,
      admin: {
        ...mod.api.admin,
        cancelEventAndRefund: (...args: unknown[]) => cancelEventAndRefundMock(...args),
      },
    },
  };
});

import { EventCancelAndRefundModal } from '@/components/admin/events/EventCancelAndRefundModal';

const defaultProps = {
  open: true,
  eventId: 7,
  eventName: 'Summer Cup 2026',
  registrationCount: 12,
  onClose: vi.fn(),
  onSuccess: vi.fn(),
  showToast: vi.fn(),
};

describe('EventCancelAndRefundModal', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('renders warning text and event name', () => {
    render(<EventCancelAndRefundModal {...defaultProps} />);
    expect(screen.getByText(testTranslate('admin.events.cancelRefund.confirmTitle'))).toBeInTheDocument();
    expect(screen.getByText('Summer Cup 2026')).toBeInTheDocument();
    expect(screen.getByText(testTranslate('admin.events.cancelRefund.warning'))).toBeInTheDocument();
  });

  it('calls api.admin.cancelEventAndRefund and shows result on success', async () => {
    cancelEventAndRefundMock.mockResolvedValue({
      totalRegistrations: 12,
      refundedCount: 10,
      skippedCount: 2,
      errors: [],
    });
    render(<EventCancelAndRefundModal {...defaultProps} />);
    fireEvent.click(screen.getByText(testTranslate('admin.events.cancelRefund.submit')));
    await waitFor(() =>
      expect(cancelEventAndRefundMock).toHaveBeenCalledWith(7),
    );
    expect(defaultProps.showToast).toHaveBeenCalledWith(testTranslate('admin.events.cancelRefund.success'));
    expect(defaultProps.onSuccess).toHaveBeenCalled();
    // Result screen should appear
    expect(screen.getByText(testTranslate('admin.events.cancelRefund.resultTitle'))).toBeInTheDocument();
  });

  it('shows error toast when api call fails', async () => {
    cancelEventAndRefundMock.mockRejectedValue(new Error('Network error'));
    render(<EventCancelAndRefundModal {...defaultProps} />);
    fireEvent.click(screen.getByText(testTranslate('admin.events.cancelRefund.submit')));
    await waitFor(() =>
      expect(defaultProps.showToast).toHaveBeenCalledWith('Network error', 'error'),
    );
    expect(defaultProps.onSuccess).not.toHaveBeenCalled();
  });

  it('shows errors list when some refunds fail', async () => {
    cancelEventAndRefundMock.mockResolvedValue({
      totalRegistrations: 3,
      refundedCount: 2,
      skippedCount: 0,
      errors: ['payment 5: Stripe declined'],
    });
    render(<EventCancelAndRefundModal {...defaultProps} />);
    fireEvent.click(screen.getByText(testTranslate('admin.events.cancelRefund.submit')));
    await waitFor(() =>
      expect(screen.getByText('payment 5: Stripe declined')).toBeInTheDocument(),
    );
  });
});
