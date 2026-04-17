import { useEffect, useState } from 'react';

const REDUCED_MOTION_QUERY = '(prefers-reduced-motion: reduce)';

/**
 * Returns `true` if the user has requested reduced motion via OS/browser
 * accessibility settings.
 *
 * Why this wrapper?
 *
 * `motion/react` also ships a `useReducedMotion` hook, but its
 * implementation reads the preference *once* on mount from a
 * module-level singleton — it does not re-render when the user
 * toggles the OS-level setting at runtime. For a long-lived SPA we
 * want the live value, so we subscribe to `matchMedia` change events
 * directly here.
 *
 * This hook is SSR-safe: if `window.matchMedia` is unavailable it
 * returns `false` (i.e. "animate normally") rather than throwing.
 *
 * Usage:
 *
 * ```tsx
 * const shouldReduceMotion = useReducedMotion();
 * <motion.div animate={{ x: shouldReduceMotion ? 0 : 100 }} />
 * ```
 */
export function useReducedMotion(): boolean {
  const [reduce, setReduce] = useState<boolean>(() => {
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
      return false;
    }
    return window.matchMedia(REDUCED_MOTION_QUERY).matches;
  });

  useEffect(() => {
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
      return;
    }
    const mql = window.matchMedia(REDUCED_MOTION_QUERY);
    // Sync current value in case it changed between render and effect
    setReduce(mql.matches);

    const onChange = (e: MediaQueryListEvent) => setReduce(e.matches);

    // Modern browsers
    if (typeof mql.addEventListener === 'function') {
      mql.addEventListener('change', onChange);
      return () => mql.removeEventListener('change', onChange);
    }

    // Legacy Safari fallback (addListener/removeListener are deprecated
    // in modern lib.dom but still present on older browsers we support).
    mql.addListener(onChange);
    return () => {
      mql.removeListener(onChange);
    };
  }, []);

  return reduce;
}

export default useReducedMotion;
