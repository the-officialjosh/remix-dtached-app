import React, { useEffect, useState, useCallback } from 'react';
import { useOnboarding } from './useOnboarding';
import { useLanguage } from '../LanguageContext';
import { useAuth } from '../AuthContext';
import { ChevronRight, ChevronLeft, Sparkles, ArrowRight, SkipForward } from 'lucide-react';

/**
 * OnboardingOverlay v4 — Zero animations. Instant snap.
 *
 * - CSS box-shadow spotlight (GPU-composited)
 * - scrollIntoView behavior: 'instant' (no smooth scroll)
 * - Zero timeouts, zero transitions, zero framer-motion
 * - Tooltip viewport-clamped
 */
export default function OnboardingOverlay() {
  const {
    isActive,
    currentStepDef,
    state,
    totalSteps,
    showWelcome,
    startTour,
    nextStep,
    prevStep,
    skipTour,
    finishTour,
    dismissWelcome,
  } = useOnboarding();
  const { t } = useLanguage();
  const { user } = useAuth();
  const [rect, setRect] = useState<DOMRect | null>(null);
  const [activePlacement, setActivePlacement] = useState(currentStepDef?.placement || 'bottom');

  // Only show onboarding on the dashboard page (checked AFTER all hooks to avoid React error #300)
  const onDashboard = typeof window !== 'undefined'
    && (window.location.pathname === '/dashboard' || window.location.pathname === '/');

  // ─── Scroll lock — prevent background scroll while tour is active ───
  useEffect(() => {
    if (isActive || showWelcome) {
      const prev = document.body.style.overflow;
      document.body.style.overflow = 'hidden';
      return () => { document.body.style.overflow = prev; };
    }
  }, [isActive, showWelcome]);

  /**
   * Resolve the target element for the current step.
   * Tries targetSelector first; falls back to mobileSelector if configured.
   * Returns the element and the placement to use.
   */
  const resolveTarget = useCallback((): { el: Element | null; placement: 'top' | 'bottom' | 'left' | 'right' } => {
    if (!currentStepDef) return { el: null, placement: 'bottom' };

    // Try primary selector first
    const primary = document.querySelector(currentStepDef.targetSelector);
    if (primary) {
      // Check if element is actually visible (not hidden lg:flex etc.)
      const r = primary.getBoundingClientRect();
      if (r.width > 0 && r.height > 0) {
        return { el: primary, placement: currentStepDef.placement };
      }
    }

    // Fall back to mobile selector
    if (currentStepDef.mobileSelector) {
      const mobile = document.querySelector(currentStepDef.mobileSelector);
      if (mobile) {
        const r = mobile.getBoundingClientRect();
        if (r.width > 0 && r.height > 0) {
          return { el: mobile, placement: currentStepDef.mobilePlacement || 'top' };
        }
      }
    }

    // Nothing visible
    return { el: primary, placement: currentStepDef.placement };
  }, [currentStepDef]);

  const measure = useCallback(() => {
    const { el, placement } = resolveTarget();
    if (el) {
      const prev = document.body.style.overflow;
      document.body.style.overflow = '';
      el.scrollIntoView({ behavior: 'instant', block: 'center' });
      setRect(el.getBoundingClientRect());
      setActivePlacement(placement);
      document.body.style.overflow = prev || 'hidden';
    } else {
      setRect(null);
    }
  }, [resolveTarget]);

  // On step change: measure with retry (target may not exist yet after tab switch)
  useEffect(() => {
    if (!isActive || !currentStepDef) { setRect(null); return; }

    let attempts = 0;
    let cancelled = false;
    const tryMeasure = () => {
      if (cancelled) return;
      const { el } = resolveTarget();
      if (el) {
        measure();
      } else if (attempts < 10) {
        attempts++;
        setTimeout(tryMeasure, 150);
      } else {
        // Element truly not found — show centered tooltip (safety fallback)
        setRect(null);
      }
    };

    const id = requestAnimationFrame(tryMeasure);
    return () => { cancelAnimationFrame(id); cancelled = true; };
  }, [isActive, currentStepDef, measure, resolveTarget]);

  // Resize handler — instant remeasure
  useEffect(() => {
    if (!isActive) return;
    const handler = () => measure();
    window.addEventListener('resize', handler);
    return () => window.removeEventListener('resize', handler);
  }, [isActive, measure]);

  const isLastStep = state.currentStep >= totalSteps - 1;
  const progress = totalSteps > 0 ? ((state.currentStep + 1) / totalSteps) * 100 : 0;

  // ─── Welcome Modal ───
  if (showWelcome && onDashboard) {
    return (
      <div
        className="fixed inset-0 z-[9999] flex items-center justify-center bg-black/70"
        onClick={dismissWelcome}
      >
        <div
          className="bg-zinc-900 border border-zinc-700 rounded-3xl p-8 max-w-md mx-4 text-center space-y-6 shadow-2xl"
          onClick={e => e.stopPropagation()}
        >
          <div className="inline-flex items-center justify-center w-16 h-16 rounded-2xl bg-yellow-500/10 border border-yellow-500/20 mx-auto">
            <Sparkles className="w-8 h-8 text-yellow-500" />
          </div>
          <div>
            <h2 className="text-2xl font-black text-white tracking-tight">
              {user?.firstName ? `${t('onboarding.welcome_hello')}, ${user.firstName}!` : t('onboarding.welcome_title')}
            </h2>
            <p className="text-zinc-400 mt-2 text-sm">
              {t('onboarding.welcome_desc')}
            </p>
          </div>
          <div className="flex gap-3 justify-center">
            <button
              onClick={() => { dismissWelcome(); skipTour(); }}
              className="px-5 py-2.5 text-xs font-bold text-zinc-500 hover:text-white transition-colors uppercase tracking-widest"
            >
              {t('onboarding.skip')}
            </button>
            <button
              onClick={() => startTour(state.role || 'PLAYER')}
              className="px-6 py-2.5 bg-yellow-500 text-black font-black text-xs uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all flex items-center gap-2"
            >
              {t('onboarding.start_tour')} <ArrowRight className="w-4 h-4" />
            </button>
          </div>
        </div>
      </div>
    );
  }

  // ─── Tour ───
  if (!isActive || !currentStepDef || !onDashboard) return null;

  // Spotlight — box-shadow cutout with subtle 200ms transition
  const pad = 10;
  const spotlightStyle: React.CSSProperties = rect
    ? {
        position: 'fixed',
        top: rect.top - pad,
        left: rect.left - pad,
        width: rect.width + pad * 2,
        height: rect.height + pad * 2,
        borderRadius: 14,
        boxShadow: '0 0 0 9999px rgba(0,0,0,0.6)',
        border: '2px solid rgba(234,179,8,0.4)',
        zIndex: 9998,
        pointerEvents: 'none' as const,
        transition: 'top 0.2s ease, left 0.2s ease, width 0.2s ease, height 0.2s ease',
      }
    : {
        position: 'fixed',
        inset: 0,
        background: 'rgba(0,0,0,0.6)',
        zIndex: 9998,
        pointerEvents: 'none' as const,
      };

  // Tooltip — viewport-clamped, responsive width for mobile
  const tooltipW = Math.min(310, window.innerWidth - 24);
  const tooltipH = 180;
  const gap = 14;
  const vw = window.innerWidth;
  const vh = window.innerHeight;
  const tooltipStyle: React.CSSProperties = { position: 'fixed', zIndex: 10000, width: tooltipW };

  if (rect) {
    switch (activePlacement) {
      case 'bottom':
        tooltipStyle.top = Math.min(rect.bottom + gap, vh - tooltipH - 8);
        tooltipStyle.left = Math.max(8, Math.min(rect.left + rect.width / 2 - tooltipW / 2, vw - tooltipW - 8));
        break;
      case 'top':
        tooltipStyle.top = Math.max(8, rect.top - gap - tooltipH);
        tooltipStyle.left = Math.max(8, Math.min(rect.left + rect.width / 2 - tooltipW / 2, vw - tooltipW - 8));
        break;
      case 'left':
        tooltipStyle.top = Math.max(8, Math.min(rect.top + rect.height / 2 - tooltipH / 2, vh - tooltipH - 8));
        tooltipStyle.left = Math.max(8, rect.left - gap - tooltipW);
        break;
      case 'right':
        tooltipStyle.top = Math.max(8, Math.min(rect.top + rect.height / 2 - tooltipH / 2, vh - tooltipH - 8));
        tooltipStyle.left = Math.min(rect.right + gap, vw - tooltipW - 8);
        break;
    }
  } else {
    tooltipStyle.top = '50%';
    tooltipStyle.left = '50%';
    tooltipStyle.transform = 'translate(-50%, -50%)';
  }

  return (
    <>
      {/* Click-to-skip backdrop */}
      <div className="fixed inset-0 z-[9997]" onClick={skipTour} />

      {/* Spotlight */}
      <div style={spotlightStyle} />

      {/* Tooltip */}
      <div style={tooltipStyle}>
        <div className="bg-zinc-900 border border-zinc-700 rounded-2xl p-5 shadow-2xl space-y-3">
          <div>
            <h3 className="text-sm font-black text-white tracking-tight">
              {t(currentStepDef.titleKey)}
            </h3>
            <p className="text-xs text-zinc-400 mt-1 leading-relaxed">
              {t(currentStepDef.descriptionKey)}
            </p>
            {isLastStep && (
              <p className="text-[10px] text-yellow-500/70 mt-2 leading-relaxed italic">
                💡 {t('onboarding.settings_hint')}
              </p>
            )}
          </div>
          <div className="space-y-1">
            <div className="h-1 bg-zinc-800 rounded-full overflow-hidden">
              <div className="h-full bg-yellow-500 rounded-full" style={{ width: `${progress}%` }} />
            </div>
            <p className="text-[10px] text-zinc-600 font-bold uppercase tracking-widest">
              {state.currentStep + 1} {t('onboarding.step_of')} {totalSteps}
            </p>
          </div>
          <div className="flex items-center justify-between">
            <button
              onClick={skipTour}
              className="text-[10px] text-zinc-600 hover:text-zinc-400 font-bold uppercase tracking-widest flex items-center gap-1"
            >
              <SkipForward className="w-3 h-3" /> {t('onboarding.skip')}
            </button>
            <div className="flex items-center gap-2">
              {state.currentStep > 0 && (
                <button
                  onClick={prevStep}
                  className="px-3 py-1.5 text-xs font-bold text-zinc-400 hover:text-white bg-zinc-800 rounded-lg flex items-center gap-1"
                >
                  <ChevronLeft className="w-3 h-3" /> {t('onboarding.back')}
                </button>
              )}
              <button
                onClick={isLastStep ? finishTour : nextStep}
                className="px-4 py-1.5 text-xs font-black text-black bg-yellow-500 rounded-lg hover:bg-yellow-400 flex items-center gap-1 uppercase tracking-wider"
              >
                {isLastStep ? t('onboarding.finish') : t('onboarding.next')} <ChevronRight className="w-3 h-3" />
              </button>
            </div>
          </div>
        </div>
      </div>
    </>
  );
}
