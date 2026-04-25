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

import RegistrationPaymentSummary from '@/components/payments/RegistrationPaymentSummary';

describe('RegistrationPaymentSummary', () => {
  it('renders all four count tiles with correct values', () => {
    render(
      <RegistrationPaymentSummary
        totalRegistrations={10}
        paid={4}
        unpaid={5}
        refunded={1}
      />,
    );

    // Values should be visible as text
    expect(screen.getByText('10')).toBeTruthy();
    expect(screen.getByText('4')).toBeTruthy();
    expect(screen.getByText('5')).toBeTruthy();
    expect(screen.getByText('1')).toBeTruthy();
  });

  it('renders labels from translation keys', () => {
    render(
      <RegistrationPaymentSummary
        totalRegistrations={3}
        paid={2}
        unpaid={1}
        refunded={0}
      />,
    );

    // Labels come from registrations.summary.* translation keys
    expect(screen.getByText('Total')).toBeTruthy();
    expect(screen.getByText('Paid')).toBeTruthy();
    expect(screen.getByText('Unpaid')).toBeTruthy();
    expect(screen.getByText('Refunded')).toBeTruthy();
  });

  it('handles all-zero counts without errors', () => {
    render(
      <RegistrationPaymentSummary
        totalRegistrations={0}
        paid={0}
        unpaid={0}
        refunded={0}
      />,
    );

    // Four zero values should render
    const zeros = screen.getAllByText('0');
    expect(zeros.length).toBe(4);
  });

  it('renders the section with an accessible aria-label', () => {
    const { container } = render(
      <RegistrationPaymentSummary
        totalRegistrations={5}
        paid={3}
        unpaid={2}
        refunded={0}
      />,
    );

    const section = container.querySelector('section[aria-label]');
    expect(section).not.toBeNull();
  });

  it('paid count gets green colour class', () => {
    const { container } = render(
      <RegistrationPaymentSummary
        totalRegistrations={5}
        paid={3}
        unpaid={2}
        refunded={0}
      />,
    );

    // The paid value "3" should be inside a green-coloured element
    const greenEl = container.querySelector('.text-green-400');
    expect(greenEl).not.toBeNull();
    expect(greenEl?.textContent).toContain('3');
  });
});
