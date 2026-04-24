import { describe, it, expect, vi, beforeEach } from 'vitest';
import { renderHook, waitFor } from '@testing-library/react';
import type { PublicSponsor } from '@/types/sponsorPlacement';

const listEventSponsors = vi.fn();

vi.mock('@/lib/api/media', () => ({
  publicApi: {
    listEventSponsors: (...args: unknown[]) => listEventSponsors(...args),
  },
}));

import { useSponsorsForEvent } from '@/components/sponsors/useSponsorsForEvent';

const sample: PublicSponsor[] = [
  { placementId: 1, name: 'Acme', logoUrl: null, websiteUrl: null, slot: 'HERO' },
];

describe('useSponsorsForEvent', () => {
  beforeEach(() => {
    listEventSponsors.mockReset();
  });

  it('returns loading: true before the request resolves', async () => {
    let resolveFn: (v: PublicSponsor[]) => void = () => {};
    listEventSponsors.mockReturnValue(
      new Promise<PublicSponsor[]>((resolve) => {
        resolveFn = resolve;
      }),
    );

    const { result } = renderHook(() => useSponsorsForEvent('summer-cup'));

    expect(result.current.loading).toBe(true);
    expect(result.current.sponsors).toEqual([]);
    expect(result.current.error).toBeNull();

    resolveFn(sample);
    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(result.current.sponsors).toEqual(sample);
  });

  it('fetches on mount using the provided slug', async () => {
    listEventSponsors.mockResolvedValue(sample);
    renderHook(() => useSponsorsForEvent('summer-cup'));
    await waitFor(() => expect(listEventSponsors).toHaveBeenCalledTimes(1));
    expect(listEventSponsors).toHaveBeenCalledWith('summer-cup', expect.objectContaining({ ttlMs: 5 * 60 * 1000 }));
  });

  it('refetches when the slug changes', async () => {
    listEventSponsors.mockResolvedValue(sample);
    const { rerender } = renderHook(
      ({ slug }: { slug: string }) => useSponsorsForEvent(slug),
      { initialProps: { slug: 'summer-cup' } },
    );

    await waitFor(() => expect(listEventSponsors).toHaveBeenCalledTimes(1));

    rerender({ slug: 'winter-cup' });
    await waitFor(() => expect(listEventSponsors).toHaveBeenCalledTimes(2));
    expect(listEventSponsors).toHaveBeenLastCalledWith('winter-cup', expect.objectContaining({ ttlMs: 5 * 60 * 1000 }));
  });

  it('exposes the error when the fetch fails', async () => {
    listEventSponsors.mockRejectedValue(new Error('boom'));
    const { result } = renderHook(() => useSponsorsForEvent('summer-cup'));

    await waitFor(() => expect(result.current.error).not.toBeNull());
    expect(result.current.error?.message).toBe('boom');
    expect(result.current.sponsors).toEqual([]);
    expect(result.current.loading).toBe(false);
  });

  it('does not fetch when the slug is null/undefined/empty', async () => {
    listEventSponsors.mockResolvedValue(sample);

    const { result: nullResult } = renderHook(() => useSponsorsForEvent(null));
    expect(nullResult.current.loading).toBe(false);

    const { result: undefResult } = renderHook(() => useSponsorsForEvent(undefined));
    expect(undefResult.current.loading).toBe(false);

    expect(listEventSponsors).not.toHaveBeenCalled();
  });
});
