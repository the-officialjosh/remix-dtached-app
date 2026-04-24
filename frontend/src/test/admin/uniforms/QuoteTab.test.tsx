import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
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

const sendQuote = vi.fn();
vi.mock('@/lib/api/uniform', async (importOriginal) => {
  const mod = await importOriginal<typeof import('@/lib/api/uniform')>();
  return {
    ...mod,
    uniformsApi: {
      ...mod.uniformsApi,
      sendQuote: (id: number, body: { amountCents: number; currency: string; quoteNotes?: string }) =>
        sendQuote(id, body),
    },
  };
});

import { QuoteTab } from '@/components/admin/uniforms/QuoteTab';

const baseRequest: UniformRequestDto = {
  id: 9,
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

describe('QuoteTab', () => {
  beforeEach(() => {
    sendQuote.mockReset();
  });

  it('submits a quote in cents', async () => {
    sendQuote.mockResolvedValue({ ...baseRequest, status: 'QUOTED', quoteAmountCents: 65000, quoteCurrency: 'CAD' });
    const onQuoted = vi.fn();
    render(<QuoteTab request={baseRequest} onQuoted={onQuoted} />);

    fireEvent.change(screen.getByLabelText(/Amount/i), { target: { value: '650.00' } });
    fireEvent.change(screen.getByLabelText(/Notes/i), { target: { value: 'First batch' } });
    fireEvent.click(screen.getByRole('button', { name: /Send quote/i }));

    await waitFor(() => expect(sendQuote).toHaveBeenCalledTimes(1));
    expect(sendQuote).toHaveBeenCalledWith(9, {
      amountCents: 65000,
      currency: 'CAD',
      quoteNotes: 'First batch',
    });
    await waitFor(() => expect(onQuoted).toHaveBeenCalledTimes(1));
  });

  it('rejects zero or negative amount', async () => {
    render(<QuoteTab request={baseRequest} onQuoted={vi.fn()} />);

    fireEvent.change(screen.getByLabelText(/Amount/i), { target: { value: '0' } });
    fireEvent.click(screen.getByRole('button', { name: /Send quote/i }));

    await waitFor(() =>
      expect(screen.getByRole('alert')).toHaveTextContent(/Amount required/i),
    );
    expect(sendQuote).not.toHaveBeenCalled();
  });

  it('disables submit when status is not PENDING or QUOTED', () => {
    render(
      <QuoteTab
        request={{ ...baseRequest, status: 'PAID' }}
        onQuoted={vi.fn()}
      />,
    );
    expect(screen.getByRole('button', { name: /Send quote/i })).toBeDisabled();
  });

  it('prefills current quote amount when already QUOTED', () => {
    render(
      <QuoteTab
        request={{
          ...baseRequest,
          status: 'QUOTED',
          quoteAmountCents: 65000,
          quoteCurrency: 'CAD',
        }}
        onQuoted={vi.fn()}
      />,
    );
    expect((screen.getByLabelText(/Amount/i) as HTMLInputElement).value).toBe('650.00');
  });

  it('prefills existing quote notes so a revise does not blank them', () => {
    render(
      <QuoteTab
        request={{
          ...baseRequest,
          status: 'QUOTED',
          quoteAmountCents: 65000,
          quoteCurrency: 'CAD',
          quoteNotes: 'First batch — 3 weeks',
        }}
        onQuoted={vi.fn()}
      />,
    );
    expect((screen.getByLabelText(/Notes/i) as HTMLTextAreaElement).value).toBe(
      'First batch — 3 weeks',
    );
  });
});
