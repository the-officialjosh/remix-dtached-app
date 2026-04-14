import { useState, useMemo, useCallback } from 'react';

/**
 * Hook for list filtering with memoized filtered result.
 * Replaces the pattern:
 *   const [filter, setFilter] = useState('ALL');
 *   const filtered = useMemo(() => items.filter(...), [items, filter]);
 *
 * @param items - source array
 * @param filterFn - predicate; receives (item, filter) — return true to include
 * @param initialFilter - starting filter value (default: 'ALL')
 */
export function useFilteredList<T, F extends string = string>(
  items: T[],
  filterFn: (item: T, filter: F) => boolean,
  initialFilter: F = 'ALL' as F
) {
  const [filter, setFilterState] = useState<F>(initialFilter);

  const setFilter = useCallback((f: F) => setFilterState(f), []);

  const filtered = useMemo(
    () => items.filter((item) => filterFn(item, filter)),
    [items, filter, filterFn]
  );

  return { filtered, filter, setFilter } as const;
}
