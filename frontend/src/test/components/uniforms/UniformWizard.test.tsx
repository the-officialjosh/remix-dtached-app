import { describe, it, expect, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { UniformWizard } from '../../../components/coach/uniforms/UniformWizard';
import type { UniformRequestDto } from '../../../lib/api/uniform';

vi.mock('../../../lib/api', () => ({
  api: {
    uniforms: {
      saveDraft: vi.fn(
        async (id: number, body: Record<string, unknown>) =>
          ({ id, ...body, roster: [], files: [], status: 'DRAFT' }) as unknown as UniformRequestDto,
      ),
      submit: vi.fn(
        async (id: number) =>
          ({ id, status: 'PENDING', roster: [], files: [] }) as unknown as UniformRequestDto,
      ),
      get: vi.fn(),
      listTemplates: vi.fn(async () => []),
    },
  },
}));

vi.mock('../../../lib/LanguageContext', () => ({
  useLanguage: () => ({ t: (k: string) => k, language: 'en' }),
}));

const baseDraft: UniformRequestDto = {
  id: 1,
  teamId: 1,
  teamName: 'Test',
  status: 'DRAFT',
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

describe('UniformWizard', () => {
  it('renders step 1 by default', () => {
    render(
      <UniformWizard initialDraft={baseDraft} teamLogoUrl={null} onSubmitted={() => {}} />,
    );
    expect(screen.getByText('uniform.step1.title')).toBeTruthy();
  });

  it('next button advances to step 2', () => {
    render(
      <UniformWizard initialDraft={baseDraft} teamLogoUrl={null} onSubmitted={() => {}} />,
    );
    fireEvent.click(screen.getByText('uniform.wizard.next'));
    expect(screen.getByText('uniform.step2.title')).toBeTruthy();
  });
});
