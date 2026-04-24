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

import PaymentStatusBadge from '@/components/payments/PaymentStatusBadge';

describe('PaymentStatusBadge', () => {
  it('renders "Completed" label and green colour for COMPLETED status', () => {
    const { container } = render(<PaymentStatusBadge status="COMPLETED" />);
    const badge = container.querySelector('span');
    expect(badge).not.toBeNull();
    expect(badge?.textContent).toContain('Completed');
    expect(badge?.className).toContain('text-green-400');
  });

  it('renders "Succeeded" label for SUCCEEDED status', () => {
    const { container } = render(<PaymentStatusBadge status="SUCCEEDED" />);
    const badge = container.querySelector('span');
    expect(badge?.textContent).toContain('Succeeded');
    expect(badge?.className).toContain('text-green-400');
  });

  it('renders "Pending" label and orange colour for PENDING status', () => {
    const { container } = render(<PaymentStatusBadge status="PENDING" />);
    const badge = container.querySelector('span');
    expect(badge?.textContent).toContain('Pending');
    expect(badge?.className).toContain('text-orange-400');
  });

  it('renders "Failed" label and red colour for FAILED status', () => {
    const { container } = render(<PaymentStatusBadge status="FAILED" />);
    const badge = container.querySelector('span');
    expect(badge?.textContent).toContain('Failed');
    expect(badge?.className).toContain('text-red-400');
  });

  it('renders "Refunded" label and zinc colour for REFUNDED status', () => {
    const { container } = render(<PaymentStatusBadge status="REFUNDED" />);
    const badge = container.querySelector('span');
    expect(badge?.textContent).toContain('Refunded');
    expect(badge?.className).toContain('text-zinc-400');
  });

  it('renders "Partially Refunded" for PARTIALLY_REFUNDED status', () => {
    const { container } = render(<PaymentStatusBadge status="PARTIALLY_REFUNDED" />);
    const badge = container.querySelector('span');
    expect(badge?.textContent).toContain('Partially Refunded');
  });

  it('renders "Disputed" label for DISPUTED status', () => {
    const { container } = render(<PaymentStatusBadge status="DISPUTED" />);
    const badge = container.querySelector('span');
    expect(badge?.textContent).toContain('Disputed');
    expect(badge?.className).toContain('text-red-400');
  });

  it('renders an icon (svg) alongside the label for accessibility', () => {
    const { container } = render(<PaymentStatusBadge status="COMPLETED" />);
    const badge = container.querySelector('span');
    // Each status has a Lucide icon rendered as an SVG child
    const svg = badge?.querySelector('svg');
    expect(svg).not.toBeNull();
  });

  it('sets aria-label with the normalised status name', () => {
    const { container } = render(<PaymentStatusBadge status="PENDING" />);
    const badge = container.querySelector('span[aria-label]');
    expect(badge?.getAttribute('aria-label')).toBe('payment-status-pending');
  });

  it('handles null status gracefully', () => {
    const { container } = render(<PaymentStatusBadge status={null} />);
    // Should not throw — renders unknown state
    expect(container.querySelector('span')).not.toBeNull();
  });

  it('is case-insensitive — lowercase "completed" resolves to completed config', () => {
    const { container } = render(<PaymentStatusBadge status="completed" />);
    const badge = container.querySelector('span');
    expect(badge?.textContent).toContain('Completed');
    expect(badge?.className).toContain('text-green-400');
  });
});
