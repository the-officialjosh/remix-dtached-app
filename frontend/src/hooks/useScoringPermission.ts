import { staffApi, type UserEventScopeType } from '../lib/api/admin';
import { useAuth } from '../lib/AuthContext';
import { useAsyncData } from './useAsyncData';

/**
 * Plan C.12 / #814 — gate live-scoring UI behind the user's SCORER scope on
 * the event that owns the game in question.
 *
 * <p>ADMIN role bypasses the per-event check (mirrors the backend evaluator).
 * STAFF must hold SCORER or event-ADMIN scope on {@code eventId}. Anyone
 * else — including coaches — is denied even if they are logged in.
 *
 * <p>Consumers should render scoring UI conditionally:
 * <pre>{@code
 *   const { canScore, loading } = useScoringPermission(eventId);
 *   if (loading) return <Spinner />;
 *   return canScore ? <ScoreButton /> : null;
 * }</pre>
 */
export function useScoringPermission(eventId: number | null | undefined) {
  const { user, isAdmin, isStaff } = useAuth();

  const shouldFetch = !isAdmin && isStaff && typeof eventId === 'number';

  const { data, loading, error } = useAsyncData<UserEventScopeType[]>(
    () => staffApi.getEventScopes(eventId as number),
    [eventId, user?.userId],
    { skip: !shouldFetch },
  );

  if (isAdmin) {
    return { canScore: true, loading: false, error: '' as const };
  }
  if (!isStaff) {
    return { canScore: false, loading: false, error: '' as const };
  }
  const scopes = data ?? [];
  const canScore = scopes.includes('SCORER') || scopes.includes('ADMIN');
  return { canScore, loading, error };
}
