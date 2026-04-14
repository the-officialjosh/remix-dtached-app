import { useState, useCallback, useMemo } from 'react';

/**
 * Hook for multi-step form navigation.
 * Handles step count + next/prev/goTo/reset.
 * Form data stays in the consumer component (varies too much to generalize).
 *
 * Usage:
 *   const { step, next, prev, goTo, reset, isFirst, isLast } = useStepNavigation(5);
 */
export function useStepNavigation(totalSteps: number, initialStep = 0) {
  const [step, setStep] = useState(initialStep);

  const next = useCallback(() => {
    setStep((s) => Math.min(s + 1, totalSteps - 1));
  }, [totalSteps]);

  const prev = useCallback(() => {
    setStep((s) => Math.max(s - 1, 0));
  }, []);

  const goTo = useCallback(
    (n: number) => {
      setStep(Math.max(0, Math.min(n, totalSteps - 1)));
    },
    [totalSteps]
  );

  const reset = useCallback(() => setStep(initialStep), [initialStep]);

  const isFirst = step === 0;
  const isLast = step === totalSteps - 1;

  return useMemo(
    () => ({ step, next, prev, goTo, reset, isFirst, isLast, setStep }),
    [step, next, prev, goTo, reset, isFirst, isLast]
  );
}
