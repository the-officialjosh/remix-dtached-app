import { act, renderHook, waitFor } from '@testing-library/react';
import { expect, it, vi } from 'vitest';
import { useScoringPermission } from '@/hooks/useScoringPermission';
import type { UserEventScopeType } from '@/lib/api/admin';

const getEventScopes = vi.hoisted(() => vi.fn());
vi.mock('@/lib/api/admin', () => ({ staffApi: { getEventScopes } }));
vi.mock('@/lib/AuthContext', () => ({
  useAuth: () => ({ user: { userId: 1 }, isStaff: true, isAdmin: false }),
}));

it('ignores late scoring permissions when staff switch events', async () => {
  let finishFirst!: (scopes: UserEventScopeType[]) => void;
  const first = new Promise<UserEventScopeType[]>(resolve => { finishFirst = resolve; });
  getEventScopes.mockReturnValueOnce(first).mockResolvedValueOnce(['MEDIA']);
  const { result, rerender } = renderHook((eventId: number) => useScoringPermission(eventId), { initialProps: 1 });
  rerender(2);
  await waitFor(() => expect(result.current.loading).toBe(false));
  expect(result.current.canScore).toBe(false);
  await act(async () => { finishFirst(['SCORER']); await first; });
  expect(result.current.canScore).toBe(false);
});

it('clears the previous event immediately if the selection is removed', async () => {
  getEventScopes.mockResolvedValueOnce(['SCORER']);
  const { result, rerender } = renderHook((id: number | null) => useScoringPermission(id), { initialProps: 2 });
  await waitFor(() => expect(result.current.canScore).toBe(true));
  rerender(null);
  expect(result.current).toEqual({ canScore: false, loading: false, error: '' });
});
