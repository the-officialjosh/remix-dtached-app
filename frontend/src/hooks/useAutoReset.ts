import { useState, useCallback, useRef, useEffect } from 'react';

/**
 * useState that auto-reverts to initialValue after delay ms when trigger() is called.
 *
 * Usage:
 *   const [copied, triggerCopied] = useAutoReset(false, 2000);
 *   onClick={() => { navigator.clipboard.writeText(text); triggerCopied(); }}
 *   {copied ? 'Copied!' : 'Copy'}
 */
export function useAutoReset<T>(initialValue: T, delay: number) {
  const [value, setValue] = useState(initialValue);
  const timerRef = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);

  const trigger = useCallback((activeValue?: T) => {
    const next = activeValue !== undefined
      ? activeValue
      : (typeof initialValue === 'boolean' ? (!initialValue as unknown as T) : initialValue);
    setValue(next);
    clearTimeout(timerRef.current);
    timerRef.current = setTimeout(() => setValue(initialValue), delay);
  }, [initialValue, delay]);

  useEffect(() => () => clearTimeout(timerRef.current), []);

  return [value, trigger, setValue] as const;
}
