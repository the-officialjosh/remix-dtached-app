import { useState, useEffect, useCallback, useRef } from 'react';

interface AsyncState<T> {
  data: T | null;
  loading: boolean;
  error: string;
}

interface UseAsyncDataResult<T> extends AsyncState<T> {
  refetch: () => void;
}

/**
 * Generic hook for async data fetching with loading/error states.
 * Replaces the repeated pattern of useState(loading) + useEffect(fetch) + cleanup.
 *
 * @param fetcher - async function that returns data
 * @param deps - dependency array (re-fetches when deps change)
 * @param options.skip - skip fetching (e.g. when token is null)
 */
export function useAsyncData<T>(
  fetcher: () => Promise<T>,
  deps: unknown[] = [],
  options: { skip?: boolean } = {}
): UseAsyncDataResult<T> {
  const [state, setState] = useState<AsyncState<T>>({
    data: null,
    loading: !options.skip,
    error: '',
  });
  const mountedRef = useRef(true);

  const load = useCallback(async () => {
    if (options.skip) return;
    setState(s => ({ ...s, loading: true, error: '' }));
    try {
      const data = await fetcher();
      if (mountedRef.current) {
        setState({ data, loading: false, error: '' });
      }
    } catch (e: unknown) {
      if (e instanceof DOMException && e.name === 'AbortError') return;
      if (mountedRef.current) {
        const msg = e instanceof Error ? e.message : 'An error occurred';
        setState(s => ({ ...s, loading: false, error: msg }));
      }
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps);

  useEffect(() => {
    mountedRef.current = true;
    const controller = new AbortController();
    load();
    return () => {
      mountedRef.current = false;
      controller.abort();
    };
  }, [load]);

  return { ...state, refetch: load };
}
