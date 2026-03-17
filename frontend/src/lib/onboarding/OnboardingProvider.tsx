import React, { createContext, useState, useCallback, useEffect } from 'react';
import type { OnboardingState, OnboardingContextValue, TourStep } from './types';
import { getStepsForRole } from './tourSteps';

const STORAGE_PREFIX = 'dtached_onboarding_';

function getStorageKey(userId: number | string): string {
  return `${STORAGE_PREFIX}${userId}`;
}

function loadState(userId: number | string): OnboardingState {
  try {
    const raw = localStorage.getItem(getStorageKey(userId));
    if (raw) return JSON.parse(raw);
  } catch { /* ignore */ }
  return { status: 'never_started', currentStep: 0, role: '', completedAt: null, skippedAt: null };
}

function saveState(userId: number | string, state: OnboardingState): void {
  try {
    localStorage.setItem(getStorageKey(userId), JSON.stringify(state));
  } catch { /* ignore */ }
}

export const OnboardingContext = createContext<OnboardingContextValue | null>(null);

interface Props {
  children: React.ReactNode;
  userId: number | string | undefined;
  userRole: string | undefined;
}

export default function OnboardingProvider({ children, userId, userRole }: Props) {
  const [state, setState] = useState<OnboardingState>(() =>
    userId ? loadState(userId) : { status: 'never_started', currentStep: 0, role: '', completedAt: null, skippedAt: null }
  );
  const [isActive, setIsActive] = useState(false);
  const [showWelcome, setShowWelcome] = useState(false);

  const steps: TourStep[] = state.role ? getStepsForRole(state.role) : [];
  const currentStepDef = isActive && steps[state.currentStep] ? steps[state.currentStep] : null;

  // Persist state changes
  useEffect(() => {
    if (userId) saveState(userId, state);
  }, [state, userId]);

  // Auto-show welcome for new users
  useEffect(() => {
    if (userId && userRole && state.status === 'never_started') {
      // Small delay so dashboard renders first
      const timer = setTimeout(() => setShowWelcome(true), 1500);
      return () => clearTimeout(timer);
    }
  }, [userId, userRole, state.status]);

  const startTour = useCallback((role: string) => {
    const newState: OnboardingState = {
      status: 'in_progress',
      currentStep: 0,
      role,
      completedAt: null,
      skippedAt: null,
    };
    setState(newState);
    setIsActive(true);
    setShowWelcome(false);
  }, []);

  const nextStep = useCallback(() => {
    const roleSteps = getStepsForRole(state.role);
    if (state.currentStep < roleSteps.length - 1) {
      setState(prev => ({ ...prev, currentStep: prev.currentStep + 1 }));
    } else {
      // Tour finished
      setState(prev => ({ ...prev, status: 'completed', completedAt: new Date().toISOString() }));
      setIsActive(false);
    }
  }, [state.role, state.currentStep]);

  const prevStep = useCallback(() => {
    if (state.currentStep > 0) {
      setState(prev => ({ ...prev, currentStep: prev.currentStep - 1 }));
    }
  }, [state.currentStep]);

  const skipTour = useCallback(() => {
    setState(prev => ({ ...prev, status: 'skipped', skippedAt: new Date().toISOString() }));
    setIsActive(false);
    setShowWelcome(false);
  }, []);

  const finishTour = useCallback(() => {
    setState(prev => ({ ...prev, status: 'completed', completedAt: new Date().toISOString() }));
    setIsActive(false);
  }, []);

  const replayTour = useCallback(() => {
    if (userRole) {
      startTour(userRole);
    }
  }, [userRole, startTour]);

  const dismissWelcome = useCallback(() => {
    setShowWelcome(false);
  }, []);

  const value: OnboardingContextValue = {
    state,
    isActive,
    currentStepDef,
    totalSteps: steps.length,
    startTour,
    nextStep,
    prevStep,
    skipTour,
    finishTour,
    replayTour,
    dismissWelcome,
    showWelcome,
  };

  return (
    <OnboardingContext.Provider value={value}>
      {children}
    </OnboardingContext.Provider>
  );
}
