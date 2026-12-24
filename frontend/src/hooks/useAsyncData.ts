import { useState, useEffect, useMemo, useCallback } from 'react';

interface AsyncState<T> {
  data: T | null;
  loading: boolean;
  error: string;
}

interface UseAsyncDataResult<T> extends AsyncState<T> {
  refetch: () => void;
}

/**
 * Fetch a selected record with a stable API method. A null ID stops loading.
 * Only a refresh of the same selection may keep its previous data on screen.
 */
export function useAsyncData<T>(
  fetcher: (id: number) => Promise<T>,
  id: number | null,
  userId?: number,
): UseAsyncDataResult<T> {
  const selection = useMemo(() => ({ fetcher, id, userId }), [fetcher, id, userId]);
  const [state, setState] = useState<AsyncState<T> & { selection: typeof selection } | null>(null);
  const [revision, setRevision] = useState(0);
  const refetch = useCallback(() => setRevision(value => value + 1), []);

  useEffect(() => {
    if (selection.id === null) return;
    let cancelled = false;
    setState(previous => ({
      selection,
      data: previous?.selection === selection ? previous.data : null,
      loading: true,
      error: '',
    }));
    selection.fetcher(selection.id).then(data => {
      if (!cancelled) setState({ selection, data, loading: false, error: '' });
    }).catch((error: unknown) => {
      if (cancelled) return;
      const message = error instanceof Error ? error.message : 'An error occurred';
      setState({ selection, data: null, loading: false, error: message });
    });
    return () => { cancelled = true; };
  }, [selection, revision]);

  if (state?.selection !== selection) {
    return { data: null, loading: id !== null, error: '', refetch };
  }
  return { data: state.data, loading: state.loading, error: state.error, refetch };
}
