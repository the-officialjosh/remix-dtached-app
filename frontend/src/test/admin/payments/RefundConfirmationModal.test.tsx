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

const adminRefundMock = vi.fn();
vi.mock('@/lib/api', async (importOriginal) => {
  const mod = await importOriginal<typeof import('@/lib/api')>();
  return {
    ...mod,
    api: {
      ...mod.api,
      payments: {
        ...mod.api.payments,
        adminRefund: (...args: unknown[]) => adminRefundMock(...args),
      },
    },
  };
});

import { RefundConfirmationModal } from '@/components/admin/payments/RefundConfirmationModal';

const defaultProps = {
  open: true,
  paymentId: 42,
  amountCents: 5000,
  onClose: vi.fn(),
  onSuccess: vi.fn(),
  showToast: vi.fn(),
};

describe('RefundConfirmationModal', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('renders the form with the full amount pre-filled', () => {
    render(<RefundConfirmationModal {...defaultProps} />);
    const input = screen.getByRole('spinbutton');
    expect(input).toHaveValue(5000);
  });

  it('shows the submit button as enabled when amount is valid', () => {
    render(<RefundConfirmationModal {...defaultProps} />);
    const btn = screen.getByText(testTranslate('admin.refund.submit'));
    expect(btn).not.toBeDisabled();
  });

  it('disables submit when amount is 0', () => {
    render(<RefundConfirmationModal {...defaultProps} />);
    const input = screen.getByRole('spinbutton');
    fireEvent.change(input, { target: { value: '0' } });
    const btn = screen.getByText(testTranslate('admin.refund.submit'));
    expect(btn).toBeDisabled();
  });

  it('calls api.payments.adminRefund on submit with no body for full refund', async () => {
    adminRefundMock.mockResolvedValue({ message: 'Payment refunded successfully', refundId: 're_x', amount: '5000' });
    render(<RefundConfirmationModal {...defaultProps} />);
    fireEvent.click(screen.getByText(testTranslate('admin.refund.submit')));
    await waitFor(() => expect(adminRefundMock).toHaveBeenCalledWith(42, undefined));
    expect(defaultProps.showToast).toHaveBeenCalledWith(testTranslate('admin.refund.success'));
    expect(defaultProps.onSuccess).toHaveBeenCalled();
    expect(defaultProps.onClose).toHaveBeenCalled();
  });

  it('calls api.payments.adminRefund with amountCents for partial refund', async () => {
    adminRefundMock.mockResolvedValue({ message: 'Partial refund issued', refundId: 're_p', amount: '2500' });
    render(<RefundConfirmationModal {...defaultProps} />);
    const input = screen.getByRole('spinbutton');
    fireEvent.change(input, { target: { value: '2500' } });
    fireEvent.click(screen.getByText(testTranslate('admin.refund.submit')));
    await waitFor(() => expect(adminRefundMock).toHaveBeenCalledWith(42, { amountCents: 2500 }));
  });

  it('shows error toast when api call fails', async () => {
    adminRefundMock.mockRejectedValue(new Error('Stripe error'));
    render(<RefundConfirmationModal {...defaultProps} />);
    fireEvent.click(screen.getByText(testTranslate('admin.refund.submit')));
    await waitFor(() =>
      expect(defaultProps.showToast).toHaveBeenCalledWith('Stripe error', 'error'),
    );
    expect(defaultProps.onSuccess).not.toHaveBeenCalled();
  });

  it('disables submit button while submitting', async () => {
    let resolve!: (v: unknown) => void;
    adminRefundMock.mockReturnValue(new Promise((r) => (resolve = r)));
    render(<RefundConfirmationModal {...defaultProps} />);
    fireEvent.click(screen.getByText(testTranslate('admin.refund.submit')));
    await waitFor(() =>
      expect(screen.getByText(testTranslate('admin.refund.submitting'))).toBeInTheDocument(),
    );
    const btn = screen.getByText(testTranslate('admin.refund.submitting'));
    expect(btn).toBeDisabled();
    resolve({ message: 'ok', refundId: 're_x', amount: '5000' });
  });
});
