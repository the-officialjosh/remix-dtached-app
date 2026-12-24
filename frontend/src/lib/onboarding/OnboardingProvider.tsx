import React, { createContext, useState, useCallback, useEffect, useRef } from 'react';
import type { OnboardingState, OnboardingContextValue, TourStep } from './types';
import { getStepsForRole } from './tourSteps';

/**
 * Bump this number whenever the tour content changes significantly.
 * Any user whose stored tourVersion < TOUR_VERSION will see the welcome modal again.
 */
const TOUR_VERSION = 8;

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
  } catch (err) { console.warn('Failed to load onboarding state:', (err as Error).message); }
  return { ...DEFAULT_STATE };
}

function saveState(userId: number | string, state: OnboardingState, role?: string): void {
  try {
    localStorage.setItem(getStorageKey(userId, role), JSON.stringify(state));
  } catch (err) { console.warn('Failed to save onboarding state:', (err as Error).message); }
}

/**
 * Check whether a TourStep has at least one visible target in the DOM right now.
 * Checks targetSelector first (visibility via bounding rect), then mobileSelector.
 */
function isStepReachable(step: TourStep): boolean {
  const trySelector = (sel: string): boolean => {
    const el = document.querySelector(sel);
    if (!el) return false;
    const r = el.getBoundingClientRect();
    return r.width > 0 && r.height > 0;
  };
  if (trySelector(step.targetSelector)) return true;
  if (step.mobileSelector && trySelector(step.mobileSelector)) return true;
  return false;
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

  /**
   * effectiveSteps: the filtered list of steps that actually have visible targets
   * on the current viewport. Computed once when the tour starts and stored in a ref
   * so it stays stable throughout the tour session.
   */
  const effectiveStepsRef = useRef<TourStep[]>([]);

  const allSteps: TourStep[] = state.role ? getStepsForRole(state.role) : [];

  // During an active tour, use the filtered list. Otherwise use all steps.
  const steps = isActive ? effectiveStepsRef.current : allSteps;
  const currentStepDef = isActive && steps[state.currentStep] ? steps[state.currentStep] : null;

  // Never persist the previous user's progress under the new account.
  const owner = useRef({ userId, userRole });
  useEffect(() => {
    if (userId && owner.current.userId === userId && owner.current.userRole === userRole) {
      saveState(userId, state, activeRole);
    }
  }, [state, userId, userRole, activeRole]);

  useEffect(() => {
    if (owner.current.userId === userId && owner.current.userRole === userRole) return;
    owner.current = { userId, userRole };
    setState(userId ? loadState(userId, userRole) : { ...DEFAULT_STATE });
    setActiveRole(userRole || '');
    setIsActive(false);
    setShowWelcome(false);
  }, [userId, userRole]);

  // Dynamic role switch (e.g. PlayerDashboard detects team → PLAYER_TEAM).
  //
  // The welcome modal is no longer auto-shown here. The dashboard banner
  // is the single nudge surface; users opt in via the banner CTA or the
  // "Replay Tutorial" buttons in settings (both call replayTour →
  // startTour directly, bypassing the modal).
  const setUserRole = useCallback((newRole: string) => {
    if (!userId || newRole === activeRole) return;
    setActiveRole(newRole);
    const loaded = loadState(userId, newRole);
    setState({ ...loaded, role: newRole });
  }, [userId, activeRole]);

  const startTour = useCallback((role: string) => {
    // Snap scroll to top so first step targets are visible
    window.scrollTo({ top: 0, behavior: 'instant' as ScrollBehavior });
    // Notify dashboards to switch to overview tab (they listen for this event)
    window.dispatchEvent(new CustomEvent('dtached-tour-start'));

    // Wait a tick for the tab switch to render, then filter steps
    requestAnimationFrame(() => {
      const roleSteps = getStepsForRole(role);
      // Filter to only steps that have at least one visible target right now
      const reachable = roleSteps.filter(isStepReachable);
      effectiveStepsRef.current = reachable.length > 0 ? reachable : roleSteps;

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
    });
  }, []);

  const nextStep = useCallback(() => {
    const effectiveLen = effectiveStepsRef.current.length;
    if (state.currentStep < effectiveLen - 1) {
      setState(prev => ({ ...prev, currentStep: prev.currentStep + 1 }));
    } else {
      setState(prev => ({ ...prev, status: 'completed', completedAt: new Date().toISOString(), tourVersion: TOUR_VERSION }));
      setIsActive(false);
    }
  }, [state.currentStep]);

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
