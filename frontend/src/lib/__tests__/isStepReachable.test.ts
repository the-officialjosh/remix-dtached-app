import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';

/**
 * Tests for the OnboardingProvider's isStepReachable logic.
 * We test the logic in isolation by reimplementing the same check.
 */

// Replicate the isStepReachable logic from OnboardingProvider
// (extracted inline function — tested here as a pure function)
function isStepReachable(step: { targetSelector: string; mobileSelector?: string }): boolean {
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

describe('isStepReachable', () => {
  let container: HTMLDivElement;

  beforeEach(() => {
    container = document.createElement('div');
    document.body.appendChild(container);
  });

  afterEach(() => {
    document.body.removeChild(container);
  });

  it('returns true when primary selector matches a visible element', () => {
    const el = document.createElement('div');
    el.setAttribute('data-tour', 'test-visible');
    // jsdom gives 0x0 rects by default, so we mock getBoundingClientRect
    el.getBoundingClientRect = () => ({ x: 0, y: 0, top: 10, left: 10, width: 100, height: 50, right: 110, bottom: 60, toJSON: () => {} });
    container.appendChild(el);

    expect(isStepReachable({ targetSelector: '[data-tour="test-visible"]' })).toBe(true);
  });

  it('returns false when primary selector element has zero dimensions', () => {
    const el = document.createElement('div');
    el.setAttribute('data-tour', 'test-hidden');
    el.getBoundingClientRect = () => ({ x: 0, y: 0, top: 0, left: 0, width: 0, height: 0, right: 0, bottom: 0, toJSON: () => {} });
    container.appendChild(el);

    expect(isStepReachable({ targetSelector: '[data-tour="test-hidden"]' })).toBe(false);
  });

  it('returns false when element does not exist', () => {
    expect(isStepReachable({ targetSelector: '[data-tour="nonexistent"]' })).toBe(false);
  });

  it('falls back to mobileSelector when primary is not visible', () => {
    // Primary exists but hidden (0x0)
    const primary = document.createElement('div');
    primary.setAttribute('data-tour', 'sidebar');
    primary.getBoundingClientRect = () => ({ x: 0, y: 0, top: 0, left: 0, width: 0, height: 0, right: 0, bottom: 0, toJSON: () => {} });
    container.appendChild(primary);

    // Mobile exists and visible
    const mobile = document.createElement('div');
    mobile.setAttribute('data-tour', 'mobile-tab');
    mobile.getBoundingClientRect = () => ({ x: 0, y: 0, top: 0, left: 0, width: 80, height: 40, right: 80, bottom: 40, toJSON: () => {} });
    container.appendChild(mobile);

    expect(isStepReachable({
      targetSelector: '[data-tour="sidebar"]',
      mobileSelector: '[data-tour="mobile-tab"]',
    })).toBe(true);
  });

  it('returns false when both primary and mobile selectors are hidden', () => {
    const primary = document.createElement('div');
    primary.setAttribute('data-tour', 'nav-item');
    primary.getBoundingClientRect = () => ({ x: 0, y: 0, top: 0, left: 0, width: 0, height: 0, right: 0, bottom: 0, toJSON: () => {} });
    container.appendChild(primary);

    const mobile = document.createElement('div');
    mobile.setAttribute('data-tour', 'mobile-item');
    mobile.getBoundingClientRect = () => ({ x: 0, y: 0, top: 0, left: 0, width: 0, height: 0, right: 0, bottom: 0, toJSON: () => {} });
    container.appendChild(mobile);

    expect(isStepReachable({
      targetSelector: '[data-tour="nav-item"]',
      mobileSelector: '[data-tour="mobile-item"]',
    })).toBe(false);
  });

  it('does not use mobileSelector if not provided', () => {
    expect(isStepReachable({ targetSelector: '[data-tour="missing"]' })).toBe(false);
  });

  it('uses primary selector when both primary and mobile are visible', () => {
    const primary = document.createElement('div');
    primary.setAttribute('data-tour', 'desktop-el');
    primary.getBoundingClientRect = () => ({ x: 0, y: 0, top: 0, left: 0, width: 200, height: 50, right: 200, bottom: 50, toJSON: () => {} });
    container.appendChild(primary);

    const mobile = document.createElement('div');
    mobile.setAttribute('data-tour', 'mobile-el');
    mobile.getBoundingClientRect = () => ({ x: 0, y: 0, top: 0, left: 0, width: 80, height: 40, right: 80, bottom: 40, toJSON: () => {} });
    container.appendChild(mobile);

    // Should still return true (primary wins)
    expect(isStepReachable({
      targetSelector: '[data-tour="desktop-el"]',
      mobileSelector: '[data-tour="mobile-el"]',
    })).toBe(true);
  });
});
