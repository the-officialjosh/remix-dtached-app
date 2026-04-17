import { useMemo } from 'react';
import type { Variants } from 'motion/react';
import { useReducedMotion } from './useReducedMotion';

/**
 * Shared motion presets for animated lists, grids, and tables.
 *
 * These presets honor the user's `prefers-reduced-motion` setting:
 * when reduce is preferred, all animations collapse to duration-0 /
 * no-op variants so content appears instantly and no per-item stagger
 * fires. Call the matching `useListContainerVariants` /
 * `useListItemVariants` hooks from inside a component so they stay
 * reactive to live preference changes.
 *
 * Why re-usable presets?
 *
 * Before this module, 30+ components each defined their own
 * `containerVariants` / `cardVariants` / `rowVariants` inline, none of
 * them honoring reduced-motion. Centralising them fixes a) the
 * accessibility issue in one place, b) inconsistent timings across the
 * app, and c) the perf hit of stagger animations on 50+ item lists
 * (the reduce path skips them entirely).
 */

// ──────────────────────────────────────────────────────────────
// Static (non-reactive) presets
//
// These are safe to use at module scope or in components that do NOT
// need live reduced-motion updates. For any user-facing list, prefer
// the hook-based variants further down so the preference is respected.
// ──────────────────────────────────────────────────────────────

/**
 * Container variants that stagger children on enter.
 * @param staggerChildren - seconds between each child's enter animation
 */
export function listContainer(staggerChildren = 0.06): Variants {
  return {
    hidden: {},
    show: { transition: { staggerChildren } },
  };
}

/**
 * Child card variants — fade + slide up + subtle scale.
 * Works well for event cards, stat cards, grid items.
 */
export const listItem: Variants = {
  hidden: { opacity: 0, y: 18 },
  show: {
    opacity: 1,
    y: 0,
    transition: { duration: 0.4, ease: [0.25, 0.46, 0.45, 0.94] },
  },
};

/**
 * Row variants for table rows — lighter fade + horizontal slide.
 */
export const listRow: Variants = {
  hidden: { opacity: 0, x: -8 },
  show: {
    opacity: 1,
    x: 0,
    transition: { duration: 0.3 },
  },
};

/**
 * Simple fade + slide-up for section headers or standalone blocks.
 */
export const fadeSlide: Variants = {
  hidden: { opacity: 0, y: 12 },
  show: {
    opacity: 1,
    y: 0,
    transition: { duration: 0.4, ease: [0.25, 0.46, 0.45, 0.94] },
  },
};

// ──────────────────────────────────────────────────────────────
// Zero-animation presets used when reduce is preferred
// ──────────────────────────────────────────────────────────────

const NO_MOTION_CONTAINER: Variants = {
  hidden: {},
  show: { transition: { staggerChildren: 0 } },
};

const NO_MOTION_ITEM: Variants = {
  hidden: { opacity: 1 },
  show: { opacity: 1, transition: { duration: 0 } },
};

// ──────────────────────────────────────────────────────────────
// Reactive, reduced-motion-aware hooks
//
// Each returns the appropriate Variants object based on the current
// prefers-reduced-motion setting. Memoised on the staggerChildren
// value so referential identity is stable between renders.
// ──────────────────────────────────────────────────────────────

export function useListContainerVariants(staggerChildren = 0.06): Variants {
  const reduce = useReducedMotion();
  return useMemo(
    () => (reduce ? NO_MOTION_CONTAINER : listContainer(staggerChildren)),
    [reduce, staggerChildren],
  );
}

export function useListItemVariants(): Variants {
  const reduce = useReducedMotion();
  return reduce ? NO_MOTION_ITEM : listItem;
}

export function useListRowVariants(): Variants {
  const reduce = useReducedMotion();
  return reduce ? NO_MOTION_ITEM : listRow;
}

export function useFadeSlideVariants(): Variants {
  const reduce = useReducedMotion();
  return reduce ? NO_MOTION_ITEM : fadeSlide;
}

/**
 * Convenience: returns `false` for `initial` when reduce is preferred,
 * which tells `motion.*` components to skip the initial animation
 * frame entirely. Useful for simple `initial={{ opacity: 0 }}` blocks
 * where swapping variants is overkill.
 */
export function useInitialAnimate(): false | 'hidden' {
  const reduce = useReducedMotion();
  return reduce ? false : 'hidden';
}
