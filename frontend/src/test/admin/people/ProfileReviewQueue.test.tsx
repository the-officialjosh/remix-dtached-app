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

const list = vi.fn();
const approve = vi.fn();
const reject = vi.fn();
const requestChanges = vi.fn();

vi.mock('@/lib/api/profileReview', () => ({
  adminProfileReviewApi: {
    list: (...a: unknown[]) => list(...a),
    approve: (...a: unknown[]) => approve(...a),
    reject: (...a: unknown[]) => reject(...a),
    requestChanges: (...a: unknown[]) => requestChanges(...a),
  },
}));

import ProfileReviewQueue from '@/components/admin/people/ProfileReviewQueue';

const sampleItem = {
  id: 1,
  playerId: 99,
  playerName: 'Jane Doe',
  position: 'QB',
  schoolClub: 'Lincoln High',
  photoUrl: null,
  teamName: 'Storm',
  status: 'PENDING' as const,
  submittedAt: '2026-04-24T10:00:00Z',
  reviewedAt: null,
  reviewedByEmail: null,
  reason: null,
};

const emptyPage = { content: [], page: 0, size: 50, totalElements: 0, totalPages: 0 };
const onePage = { content: [sampleItem], page: 0, size: 50, totalElements: 1, totalPages: 1 };

describe('ProfileReviewQueue', () => {
  beforeEach(() => {
    list.mockReset();
    approve.mockReset();
    reject.mockReset();
    requestChanges.mockReset();
  });

  it('renders empty state when no reviews', async () => {
    list.mockResolvedValueOnce(emptyPage);
    render(<ProfileReviewQueue />);
    await waitFor(() => expect(screen.getByText(/all profiles reviewed/i)).toBeInTheDocument());
  });

  it('lists rows and switches status filter', async () => {
    list.mockResolvedValue(onePage);
    render(<ProfileReviewQueue />);
    await waitFor(() => expect(screen.getByText('Jane Doe')).toBeInTheDocument());

    fireEvent.click(screen.getByRole('tab', { name: /approved/i }));
    await waitFor(() => expect(list).toHaveBeenCalledWith('APPROVED', 0, 50));
  });

  it('disables reject confirmation until reason is entered', async () => {
    list.mockResolvedValue(onePage);
    reject.mockResolvedValue(sampleItem);
    render(<ProfileReviewQueue />);
    await waitFor(() => expect(screen.getByText('Jane Doe')).toBeInTheDocument());

    // Open detail panel
    fireEvent.click(screen.getByText('Jane Doe'));
    // First reject click reveals textarea (no API call yet)
    fireEvent.click(screen.getByRole('button', { name: /reject/i }));
    expect(reject).not.toHaveBeenCalled();

    // The reject button should be disabled until a reason is typed
    const rejectBtn = screen.getByRole('button', { name: /reject/i }) as HTMLButtonElement;
    expect(rejectBtn.disabled).toBe(true);

    // Fill the reason
    const textarea = screen.getByPlaceholderText(/explain the decision/i);
    fireEvent.change(textarea, { target: { value: 'external links' } });
    expect((screen.getByRole('button', { name: /reject/i }) as HTMLButtonElement).disabled).toBe(false);

    fireEvent.click(screen.getByRole('button', { name: /reject/i }));
    await waitFor(() => expect(reject).toHaveBeenCalledWith(99, 'external links'));
  });

  it('approve does not require a reason', async () => {
    list.mockResolvedValue(onePage);
    approve.mockResolvedValue(sampleItem);
    render(<ProfileReviewQueue />);
    await waitFor(() => expect(screen.getByText('Jane Doe')).toBeInTheDocument());

    fireEvent.click(screen.getByText('Jane Doe'));
    fireEvent.click(screen.getByRole('button', { name: /approve/i }));
    await waitFor(() => expect(approve).toHaveBeenCalledWith(99));
  });
});
