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

const checkoutUniformRequest = vi.fn();
vi.mock('@/lib/api/payment', () => ({
  paymentsApi: {
    checkoutUniformRequest: (id: number) => checkoutUniformRequest(id),
  },
}));

import { QuoteReviewScreen } from '@/components/coach/uniforms/QuoteReviewScreen';

const quotedRequest: UniformRequestDto = {
  id: 9,
  teamId: 5,
  teamName: 'Raiders',
  status: 'QUOTED',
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
  quoteAmountCents: 65000,
  quoteCurrency: 'CAD',
  quoteNotes: null,
  submittedAt: null,
  quotedAt: null,
  roster: [],
  files: [],
};

describe('QuoteReviewScreen', () => {
  const originalLocation = window.location;

  beforeEach(() => {
    checkoutUniformRequest.mockReset();
    // Stub window.location.assign so redirect does not navigate.
    Object.defineProperty(window, 'location', {
      configurable: true,
      value: { ...originalLocation, assign: vi.fn() },
    });
  });

  it('renders the amount and currency', () => {
    render(<QuoteReviewScreen request={quotedRequest} />);
    expect(screen.getByText('$650.00 CAD')).toBeInTheDocument();
  });

  it('renders nothing when amount is null', () => {
    const { container } = render(
      <QuoteReviewScreen request={{ ...quotedRequest, quoteAmountCents: null }} />,
    );
    expect(container).toBeEmptyDOMElement();
  });

  it('redirects to Stripe URL on pay click', async () => {
    checkoutUniformRequest.mockResolvedValue({
      sessionId: 'cs_1',
      url: 'https://stripe.example/checkout',
    });
    render(<QuoteReviewScreen request={quotedRequest} />);

    fireEvent.click(screen.getByRole('button', { name: /Pay the quote/i }));

    await waitFor(() => expect(checkoutUniformRequest).toHaveBeenCalledWith(9));
    await waitFor(() =>
      expect(window.location.assign).toHaveBeenCalledWith('https://stripe.example/checkout'),
    );
  });

  it('renders admin quote notes when present', () => {
    render(
      <QuoteReviewScreen
        request={{ ...quotedRequest, quoteNotes: 'Includes shipping to HQ' }}
      />,
    );
    expect(screen.getByText(/Team notes/i)).toBeInTheDocument();
    expect(screen.getByText('Includes shipping to HQ')).toBeInTheDocument();
  });

  it('omits the notes block when quoteNotes is null', () => {
    render(<QuoteReviewScreen request={quotedRequest} />);
    expect(screen.queryByText(/Team notes/i)).not.toBeInTheDocument();
  });

  it('shows an error when checkout fails', async () => {
    checkoutUniformRequest.mockRejectedValue(new Error('Boom'));
    render(<QuoteReviewScreen request={quotedRequest} />);

    fireEvent.click(screen.getByRole('button', { name: /Pay the quote/i }));

    await waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent(/Boom/));
  });
});
