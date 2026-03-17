import { describe, it, expect } from 'vitest';
import {
  getStepsForRole,
  PLAYER_FREE_AGENT_STEPS,
  PLAYER_TEAM_STEPS,
  COACH_STEPS,
  STAFF_STEPS,
  ADMIN_STEPS,
} from '../onboarding/tourSteps';
import { translations } from '../translations';

describe('tourSteps', () => {
  describe('getStepsForRole', () => {
    it('returns PLAYER_FREE_AGENT_STEPS for PLAYER role', () => {
      expect(getStepsForRole('PLAYER')).toBe(PLAYER_FREE_AGENT_STEPS);
    });

    it('returns PLAYER_FREE_AGENT_STEPS for PLAYER_FREE_AGENT role', () => {
      expect(getStepsForRole('PLAYER_FREE_AGENT')).toBe(PLAYER_FREE_AGENT_STEPS);
    });

    it('returns PLAYER_TEAM_STEPS for PLAYER_TEAM role', () => {
      expect(getStepsForRole('PLAYER_TEAM')).toBe(PLAYER_TEAM_STEPS);
    });

    it('returns COACH_STEPS for COACH role', () => {
      expect(getStepsForRole('COACH')).toBe(COACH_STEPS);
    });

    it('returns COACH_STEPS for TEAM_MANAGER role', () => {
      expect(getStepsForRole('TEAM_MANAGER')).toBe(COACH_STEPS);
    });

    it('returns STAFF_STEPS for STAFF role', () => {
      expect(getStepsForRole('STAFF')).toBe(STAFF_STEPS);
    });

    it('returns ADMIN_STEPS for ADMIN role', () => {
      expect(getStepsForRole('ADMIN')).toBe(ADMIN_STEPS);
    });

    it('returns PLAYER_FREE_AGENT_STEPS for unknown role (fallback)', () => {
      expect(getStepsForRole('UNKNOWN')).toBe(PLAYER_FREE_AGENT_STEPS);
    });

    it('is case-insensitive', () => {
      expect(getStepsForRole('coach')).toBe(COACH_STEPS);
      expect(getStepsForRole('admin')).toBe(ADMIN_STEPS);
      expect(getStepsForRole('player_team')).toBe(PLAYER_TEAM_STEPS);
    });
  });

  describe('step structure', () => {
    const allSteps = [
      ...PLAYER_FREE_AGENT_STEPS,
      ...PLAYER_TEAM_STEPS,
      ...COACH_STEPS,
      ...STAFF_STEPS,
      ...ADMIN_STEPS,
    ];

    it('every step has required fields', () => {
      for (const step of allSteps) {
        expect(step.id).toBeTruthy();
        expect(step.targetSelector).toBeTruthy();
        expect(step.titleKey).toBeTruthy();
        expect(step.descriptionKey).toBeTruthy();
        expect(['top', 'bottom', 'left', 'right']).toContain(step.placement);
      }
    });

    it('has no duplicate step IDs across all roles', () => {
      const ids = allSteps.map(s => s.id);
      const duplicates = ids.filter((id, i) => ids.indexOf(id) !== i);
      expect(duplicates).toEqual([]);
    });

    it('every titleKey and descriptionKey exists in translations', () => {
      const missing: string[] = [];
      for (const step of allSteps) {
        if (!translations[step.titleKey]) missing.push(step.titleKey);
        if (!translations[step.descriptionKey]) missing.push(step.descriptionKey);
      }
      expect(missing).toEqual([]);
    });

    it('every targetSelector starts with [data-tour=', () => {
      for (const step of allSteps) {
        expect(step.targetSelector).toMatch(/^\[data-tour="/);
      }
    });

    it('every mobileSelector (if set) starts with [data-tour=', () => {
      for (const step of allSteps) {
        if (step.mobileSelector) {
          expect(step.mobileSelector).toMatch(/^\[data-tour="/);
        }
      }
    });

    it('mobilePlacement (if set) is a valid placement', () => {
      for (const step of allSteps) {
        if (step.mobilePlacement) {
          expect(['top', 'bottom', 'left', 'right']).toContain(step.mobilePlacement);
        }
      }
    });
  });

  describe('step counts', () => {
    it('PLAYER_FREE_AGENT_STEPS has at least 4 steps', () => {
      expect(PLAYER_FREE_AGENT_STEPS.length).toBeGreaterThanOrEqual(4);
    });

    it('PLAYER_TEAM_STEPS has at least 3 steps', () => {
      expect(PLAYER_TEAM_STEPS.length).toBeGreaterThanOrEqual(3);
    });

    it('COACH_STEPS has at least 6 steps', () => {
      expect(COACH_STEPS.length).toBeGreaterThanOrEqual(6);
    });

    it('ADMIN_STEPS has at least 4 steps', () => {
      expect(ADMIN_STEPS.length).toBeGreaterThanOrEqual(4);
    });
  });
});
