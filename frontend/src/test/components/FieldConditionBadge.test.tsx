import { describe, it, expect, vi } from 'vitest';
import { render, screen } from '@testing-library/react';

/**
 * A.8 follow-up (#918) — color/aria contract for the shared field-condition
 * badge. Renders a single span with the per-condition palette and an
 * aria-label that includes the translated condition name.
 */

vi.mock('@/lib/LanguageContext', () => {
  const stableT = (k: string) => k;
  return { useLanguage: () => ({ t: stableT, language: 'en' }) };
});

import FieldConditionBadge from '@/components/shared/FieldConditionBadge';
import type { ScheduleFieldCondition } from '@/lib/api/schedule';

describe('FieldConditionBadge', () => {
  it('renders nothing when condition is null', () => {
    const { container } = render(<FieldConditionBadge condition={null} />);
    expect(container.firstChild).toBeNull();
  });

  it('renders nothing when condition is undefined', () => {
    const { container } = render(<FieldConditionBadge condition={undefined} />);
    expect(container.firstChild).toBeNull();
  });

  const cases: Array<{ condition: ScheduleFieldCondition; tone: string; labelKey: string }> = [
    { condition: 'EXCELLENT', tone: 'text-green-400', labelKey: 'events.field.condition.excellent' },
    { condition: 'GOOD', tone: 'text-blue-400', labelKey: 'events.field.condition.good' },
    { condition: 'FAIR', tone: 'text-yellow-400', labelKey: 'events.field.condition.fair' },
    { condition: 'POOR', tone: 'text-red-400', labelKey: 'events.field.condition.poor' },
  ];

  for (const c of cases) {
    it(`renders ${c.condition} with the expected color + aria-label`, () => {
      render(<FieldConditionBadge condition={c.condition} />);
      const badge = screen.getByRole('status');
      expect(badge).not.toBeNull();
      expect(badge.className).toContain(c.tone);
      expect(badge.textContent).toBe(c.labelKey);
      // aria-label includes translated label key + condition.label key prefix
      expect(badge.getAttribute('aria-label')).toContain('events.field.condition.label');
      expect(badge.getAttribute('aria-label')).toContain(c.labelKey);
    });
  }
});
