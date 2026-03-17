import React, { createContext, useState, useCallback, useEffect, useRef } from 'react';
import type { OnboardingState, OnboardingContextValue, TourStep } from './types';
import { getStepsForRole } from './tourSteps';

/**
 * Bump this number whenever the tour content changes significantly.
 * Any user whose stored tourVersion < TOUR_VERSION will see the welcome modal again.
 */
const TOUR_VERSION = 3;

const STORAGE_PREFIX = 'dtached_onboarding_';

function getStorageKey(userId: number | string, role?: string): string {
  // Per-role keys so free-agent and team-member tours are tracked independently
  const suffix = role ? `_${role.toLowerCase()}` : '';
  return `${STORAGE_PREFIX}${userId}${suffix}`;
}

const DEFAULT_STATE: OnboardingState = {
  status: 'never_started',
  currentStep: 0,
  role: '',
  completedAt: null,
  skippedAt: null,
  tourVersion: 0,
};

function loadState(userId: number | string, role?: string): OnboardingState {
  try {
    const raw = localStorage.getItem(getStorageKey(userId, role));
    if (raw) {
      const parsed: OnboardingState = JSON.parse(raw);
      // Version mismatch → reset so existing users see the new tour
      if (!parsed.tourVersion || parsed.tourVersion < TOUR_VERSION) {
        return { ...DEFAULT_STATE, tourVersion: 0 };
      }
      return parsed;
    }
  } catch { /* ignore */ }
  return { ...DEFAULT_STATE };
}

function saveState(userId: number | string, state: OnboardingState, role?: string): void {
  try {
    localStorage.setItem(getStorageKey(userId, role), JSON.stringify(state));
  } catch { /* ignore */ }
}

export const OnboardingContext = createContext<OnboardingContextValue | null>(null);

interface Props {
  children: React.ReactNode;
  userId: number | string | undefined;
  userRole: string | undefined;
}

export default function OnboardingProvider({ children, userId, userRole }: Props) {
  const [activeRole, setActiveRole] = useState(userRole || '');
  const [state, setState] = useState<OnboardingState>(() =>
    userId ? loadState(userId, userRole) : { ...DEFAULT_STATE }
  );
  const [isActive, setIsActive] = useState(false);
  const [showWelcome, setShowWelcome] = useState(false);
  const welcomeTriggered = useRef<string>('');

  const steps: TourStep[] = state.role ? getStepsForRole(state.role) : [];
  const currentStepDef = isActive && steps[state.currentStep] ? steps[state.currentStep] : null;

  // Persist state changes — use activeRole for per-role storage
  useEffect(() => {
    if (userId) saveState(userId, state, activeRole);
  }, [state, userId, activeRole]);

  // Re-load state when userId changes (e.g. login/logout)
  useEffect(() => {
    if (userId) {
      setState(loadState(userId, userRole));
      setActiveRole(userRole || '');
      welcomeTriggered.current = '';
    }
  }, [userId]);

  // Dynamic role switch (e.g. PlayerDashboard detects team → PLAYER_TEAM)
  const setUserRole = useCallback((newRole: string) => {
    if (!userId || newRole === activeRole) return;
    setActiveRole(newRole);
    const loaded = loadState(userId, newRole);
    setState({ ...loaded, role: newRole });
    // Check if this role's tour needs to show
    if (loaded.status === 'never_started' || !loaded.tourVersion || loaded.tourVersion < TOUR_VERSION) {
      if (welcomeTriggered.current !== newRole) {
        welcomeTriggered.current = newRole;
        setState(prev => ({ ...prev, role: newRole, status: 'never_started', tourVersion: 0 }));
        setTimeout(() => setShowWelcome(true), 1500);
      }
    }
  }, [userId, activeRole]);

  // Auto-show welcome for:
  // - New users (status === 'never_started')
  // - Existing users with outdated tour version
  // Only once per role per session.
  useEffect(() => {
    if (!userId || !userRole || welcomeTriggered.current === userRole) return;

    const shouldShow =
      state.status === 'never_started' ||
      (!state.tourVersion || state.tourVersion < TOUR_VERSION);

    if (shouldShow) {
      welcomeTriggered.current = userRole;
      // Update role in state for the welcome modal to use
      setState(prev => ({ ...prev, role: userRole, status: 'never_started', tourVersion: 0 }));
      const timer = setTimeout(() => setShowWelcome(true), 2000);
      return () => clearTimeout(timer);
    }
  }, [userId, userRole, state.status, state.tourVersion]);

  const startTour = useCallback((role: string) => {
    // Snap scroll to top so first step targets are visible
    window.scrollTo({ top: 0, behavior: 'instant' as ScrollBehavior });
    // Notify dashboards to switch to overview tab (they listen for this event)
    window.dispatchEvent(new CustomEvent('dtached-tour-start'));
    const newState: OnboardingState = {
      status: 'in_progress',
      currentStep: 0,
      role,
      completedAt: null,
      skippedAt: null,
      tourVersion: TOUR_VERSION,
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
      setState(prev => ({ ...prev, status: 'completed', completedAt: new Date().toISOString(), tourVersion: TOUR_VERSION }));
      setIsActive(false);
    }
  }, [state.role, state.currentStep]);

  const prevStep = useCallback(() => {
    if (state.currentStep > 0) {
      setState(prev => ({ ...prev, currentStep: prev.currentStep - 1 }));
    }
  }, [state.currentStep]);

  const skipTour = useCallback(() => {
    setState(prev => ({ ...prev, status: 'skipped', skippedAt: new Date().toISOString(), tourVersion: TOUR_VERSION }));
    setIsActive(false);
    setShowWelcome(false);
  }, []);

  const finishTour = useCallback(() => {
    setState(prev => ({ ...prev, status: 'completed', completedAt: new Date().toISOString(), tourVersion: TOUR_VERSION }));
    setIsActive(false);
  }, []);

  const replayTour = useCallback(() => {
    if (activeRole) {
      startTour(activeRole);
    }
  }, [activeRole, startTour]);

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
    setUserRole,
  };

  return (
    <OnboardingContext.Provider value={value}>
      {children}
    </OnboardingContext.Provider>
  );
}
