import { describe, it, expect, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { translations } from '@/lib/translations';
import type { UniformRequestDto } from '@/lib/api/uniform';

function testTranslate(key: string): string {
  const entry = translations[key];
  if (entry) return entry.en || key;
  const last = key.split('.').pop() ?? key;
  return last.replace(/_/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase());
}

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: testTranslate }),
}));

import { UniformRequestDrawer } from '@/components/admin/uniforms/UniformRequestDrawer';

const baseRequest: UniformRequestDto = {
  id: 42,
  teamId: 5,
  teamName: 'Raiders',
  status: 'PENDING',
  shippingStreet: null,
  shippingApt: null,
  shippingCity: null,
  shippingProvince: null,
  shippingPostal: null,
  neededByDate: null,
  firstEventDate: null,
  designPath: null,
  templateId: null,
  primaryColor: null,
  secondaryColor: null,
  fontChoice: null,
  namesOnBack: null,
  designNotes: null,
  quoteAmountCents: null,
  quoteCurrency: null,
  quoteNotes: null,
  submittedAt: null,
  quotedAt: null,
  roster: [],
  files: [],
};

describe('UniformRequestDrawer', () => {
  it('renders the panel as a dialog above the sticky global header (z-50+)', () => {
    render(<UniformRequestDrawer request={baseRequest} onClose={vi.fn()} />);

    // Panel must expose dialog semantics so screen readers announce it.
    const panel = screen.getByRole('dialog');
    expect(panel).toBeInTheDocument();

    // Panel must outrank the global Header (sticky top-0 z-50 in layout/Header.tsx)
    // so the drawer's title row + tab strip are not hidden behind it.
    expect(panel.className).toMatch(/\bz-(?:50|\[\d{2,}\])\b/);
  });

  it('closes when the backdrop is clicked', () => {
    const onClose = vi.fn();
    render(<UniformRequestDrawer request={baseRequest} onClose={onClose} />);

    const backdrop = document.querySelector('[data-testid="drawer-backdrop"]');
    expect(backdrop).not.toBeNull();
    fireEvent.click(backdrop as Element);
    expect(onClose).toHaveBeenCalledTimes(1);
  });
});
