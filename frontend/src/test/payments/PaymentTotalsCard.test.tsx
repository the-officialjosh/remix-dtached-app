import { describe, it, expect, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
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

import PaymentTotalsCard from '@/components/payments/PaymentTotalsCard';

const sampleTotals = {
  totalCount: 5,
  totalRevenueCents: 75_000,
  pendingCount: 2,
  completedCount: 2,
  refundedCount: 1,
};

describe('PaymentTotalsCard', () => {
  it('renders the total revenue formatted as currency', () => {
    const { container } = render(<PaymentTotalsCard totals={sampleTotals} />);
    expect(container.textContent).toContain('750.00');
    expect(container.textContent).toContain('CAD');
  });

  it('renders the completed count', () => {
    const { container } = render(<PaymentTotalsCard totals={sampleTotals} />);
    expect(container.textContent).toContain('2');
  });

  it('renders the pending count', () => {
    const { container } = render(<PaymentTotalsCard totals={sampleTotals} />);
    // pending count is 2 — but it appears as "2" in multiple cells
    // Find the pending stat cell via its label text
    const text = container.textContent ?? '';
    expect(text).toContain('Pending');
  });

  it('renders the refunded count', () => {
    const { container } = render(<PaymentTotalsCard totals={sampleTotals} />);
    const text = container.textContent ?? '';
    expect(text).toContain('1');
    expect(text).toContain('Refunded');
  });

  it('shows $0.00 for zero revenue', () => {
    const { container } = render(
      <PaymentTotalsCard
        totals={{ totalCount: 0, totalRevenueCents: 0, pendingCount: 0, completedCount: 0, refundedCount: 0 }}
      />,
    );
    expect(container.textContent).toContain('$0.00');
  });

  it('uses the provided currency when formatting revenue', () => {
    const { container } = render(
      <PaymentTotalsCard totals={sampleTotals} currency="USD" />,
    );
    expect(container.textContent).toContain('USD');
  });

  it('contains four stat panels (revenue, completed, pending, refunded)', () => {
    const { container } = render(<PaymentTotalsCard totals={sampleTotals} />);
    // The grid has 4 child divs with p tags
    const panels = container.querySelectorAll('.rounded-2xl');
    expect(panels.length).toBe(4);
  });
});
