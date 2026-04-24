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

import DiscrepancyBadge from '@/components/admin/reconciliation/DiscrepancyBadge';

describe('DiscrepancyBadge', () => {
  it('renders nothing when type is null', () => {
    const { container } = render(<DiscrepancyBadge type={null} />);
    expect(container.firstChild).toBeNull();
  });

  it('renders nothing when type is undefined', () => {
    const { container } = render(<DiscrepancyBadge type={undefined} />);
    expect(container.firstChild).toBeNull();
  });

  it('renders UNPROCESSED_EVENT with orange colour and correct label', () => {
    const { container } = render(<DiscrepancyBadge type="UNPROCESSED_EVENT" />);
    const badge = container.querySelector('span');
    expect(badge).not.toBeNull();
    expect(badge?.getAttribute('aria-label')).toBe('discrepancy-unprocessed_event');
    expect(badge?.className).toContain('text-orange-300');
    expect(badge?.textContent?.toLowerCase()).toContain('unprocessed');
  });

  it('renders ORPHANED_CHARGE with red colour and correct label', () => {
    const { container } = render(<DiscrepancyBadge type="ORPHANED_CHARGE" />);
    const badge = container.querySelector('span');
    expect(badge).not.toBeNull();
    expect(badge?.getAttribute('aria-label')).toBe('discrepancy-orphaned_charge');
    expect(badge?.className).toContain('text-red-300');
    expect(badge?.textContent?.toLowerCase()).toContain('orphan');
  });

  it('renders unknown type with fallback styling and raw type as label', () => {
    const { container } = render(<DiscrepancyBadge type="SOME_NEW_TYPE" />);
    const badge = container.querySelector('span');
    expect(badge).not.toBeNull();
    expect(badge?.getAttribute('aria-label')).toBe('discrepancy-some_new_type');
    expect(badge?.textContent).toContain('SOME_NEW_TYPE');
  });

  it('renders correctly when accessed via aria-label (accessible variant)', () => {
    render(<DiscrepancyBadge type="UNPROCESSED_EVENT" />);
    expect(screen.getByLabelText('discrepancy-unprocessed_event')).toBeTruthy();
  });
});
