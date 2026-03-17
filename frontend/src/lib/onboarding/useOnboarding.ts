import { useContext } from 'react';
import { OnboardingContext } from './OnboardingProvider';
import type { OnboardingContextValue } from './types';

/**
 * Hook to consume the onboarding context.
 * Must be used within an OnboardingProvider.
 */
export function useOnboarding(): OnboardingContextValue {
  const ctx = useContext(OnboardingContext);
  if (!ctx) {
    // Return a no-op fallback so components outside the provider don't crash
    return {
      state: { status: 'never_started', currentStep: 0, role: '', completedAt: null, skippedAt: null },
      isActive: false,
      currentStepDef: null,
      totalSteps: 0,
      startTour: () => {},
      nextStep: () => {},
      prevStep: () => {},
      skipTour: () => {},
      finishTour: () => {},
      replayTour: () => {},
      dismissWelcome: () => {},
      showWelcome: false,
      setUserRole: () => {},
    };
  }
  return ctx;
}
