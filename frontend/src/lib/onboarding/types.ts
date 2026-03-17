/** Onboarding tour system types */

export type OnboardingStatus = 'never_started' | 'in_progress' | 'completed' | 'skipped';

export interface OnboardingState {
  status: OnboardingStatus;
  currentStep: number;
  role: string;
  completedAt: string | null;
  skippedAt: string | null;
  /** Tour content version — when this mismatches TOUR_VERSION the welcome modal re-shows */
  tourVersion?: number;
}

export interface TourStep {
  id: string;
  /** CSS selector for the element to highlight (desktop) */
  targetSelector: string;
  /** Fallback selector for mobile — used when targetSelector element is not visible */
  mobileSelector?: string;
  /** Translation key for the step title */
  titleKey: string;
  /** Translation key for the step description */
  descriptionKey: string;
  /** Tooltip placement relative to target */
  placement: 'top' | 'bottom' | 'left' | 'right';
  /** Placement override when using mobileSelector */
  mobilePlacement?: 'top' | 'bottom' | 'left' | 'right';
  /** Tab or route to navigate to before showing this step */
  navigateTo?: string;
}

export interface OnboardingContextValue {
  /** Current onboarding state */
  state: OnboardingState;
  /** Whether the tour overlay is currently visible */
  isActive: boolean;
  /** Current step definition */
  currentStepDef: TourStep | null;
  /** Total steps in the current tour */
  totalSteps: number;
  /** Start tour for a given role */
  startTour: (role: string) => void;
  /** Advance to next step */
  nextStep: () => void;
  /** Go back one step */
  prevStep: () => void;
  /** Skip the tour */
  skipTour: () => void;
  /** Finish the tour */
  finishTour: () => void;
  /** Replay the tour */
  replayTour: () => void;
  /** Dismiss the welcome modal */
  dismissWelcome: () => void;
  /** Whether to show the welcome modal */
  showWelcome: boolean;
  /** Dynamically update the user role (e.g. PLAYER_FREE_AGENT → PLAYER_TEAM) */
  setUserRole: (role: string) => void;
}
