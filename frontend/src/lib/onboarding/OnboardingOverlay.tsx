import React, { useEffect, useState, useRef, useCallback } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import { useOnboarding } from './useOnboarding';
import { useLanguage } from '../LanguageContext';
import { ChevronRight, ChevronLeft, Sparkles, ArrowRight, SkipForward } from 'lucide-react';

/**
 * OnboardingOverlay v3 — Lightweight, mobile-friendly.
 *
 * Uses CSS box-shadow for the spotlight cutout (GPU-accelerated, no SVG).
 * Tooltip is positioned with simple CSS, no framer-motion animations on it.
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

  // Rect of the highlighted element (viewport coords from getBoundingClientRect)
  const [rect, setRect] = useState<DOMRect | null>(null);
  const measureRef = useRef<ReturnType<typeof setTimeout>>();
  const stepIdRef = useRef('');

  const doMeasure = useCallback(() => {
    if (!currentStepDef) { setRect(null); return; }
    const el = document.querySelector(currentStepDef.targetSelector);
    if (el) {
      setRect(el.getBoundingClientRect());
    } else {
      setRect(null);
    }
  }, [currentStepDef]);

  // On step change: scroll into view once, then measure
  useEffect(() => {
    if (!isActive || !currentStepDef) { setRect(null); return; }

    const id = currentStepDef.id;
    const isNewStep = id !== stepIdRef.current;
    stepIdRef.current = id;

    if (isNewStep) {
      // Wait for lazy-rendered content
      const t1 = setTimeout(() => {
        const el = document.querySelector(currentStepDef.targetSelector);
        if (el) {
          el.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
        }
        // Measure after scroll finishes
        const t2 = setTimeout(doMeasure, 400);
        measureRef.current = t2;
      }, 150);
      return () => { clearTimeout(t1); clearTimeout(measureRef.current); };
    }

    doMeasure();
  }, [isActive, currentStepDef, doMeasure]);

  // Debounced resize — 250ms
  useEffect(() => {
    if (!isActive) return;
    let timer: ReturnType<typeof setTimeout>;
    const handler = () => { clearTimeout(timer); timer = setTimeout(doMeasure, 250); };
    window.addEventListener('resize', handler);
    return () => { window.removeEventListener('resize', handler); clearTimeout(timer); };
  }, [isActive, doMeasure]);

  const isLastStep = state.currentStep >= totalSteps - 1;
  const progress = totalSteps > 0 ? ((state.currentStep + 1) / totalSteps) * 100 : 0;

  // ─── Welcome Modal ───
  if (showWelcome) {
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
              {t('onboarding.welcome_title')}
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

  // ─── Tour Overlay ───
  if (!isActive || !currentStepDef) return null;

  // Spotlight position (CSS box-shadow creates darkened overlay with a cutout)
  const spotlightPad = 10;
  const spotlightStyle: React.CSSProperties = rect
    ? {
        position: 'fixed',
        top: rect.top - spotlightPad,
        left: rect.left - spotlightPad,
        width: rect.width + spotlightPad * 2,
        height: rect.height + spotlightPad * 2,
        borderRadius: '14px',
        boxShadow: '0 0 0 9999px rgba(0,0,0,0.6)',
        zIndex: 9998,
        pointerEvents: 'none' as const,
        border: '2px solid rgba(234,179,8,0.4)',
        transition: 'top 0.3s ease, left 0.3s ease, width 0.3s ease, height 0.3s ease',
      }
    : {
        position: 'fixed',
        top: 0,
        left: 0,
        width: '100vw',
        height: '100vh',
        background: 'rgba(0,0,0,0.6)',
        zIndex: 9998,
        pointerEvents: 'none' as const,
      };

  // Tooltip position — keep it in viewport
  const tooltipStyle: React.CSSProperties = { position: 'fixed', zIndex: 10000 };
  const pad = 16;
  if (rect) {
    const vw = window.innerWidth;
    const vh = window.innerHeight;

    switch (currentStepDef.placement) {
      case 'bottom':
        tooltipStyle.top = Math.min(rect.bottom + pad, vh - 220);
        tooltipStyle.left = Math.max(12, Math.min(rect.left + rect.width / 2 - 160, vw - 340));
        break;
      case 'top':
        tooltipStyle.top = Math.max(12, rect.top - pad - 180);
        tooltipStyle.left = Math.max(12, Math.min(rect.left + rect.width / 2 - 160, vw - 340));
        break;
      case 'left':
        tooltipStyle.top = Math.max(12, Math.min(rect.top + rect.height / 2 - 90, vh - 220));
        tooltipStyle.left = Math.max(12, rect.left - pad - 320);
        break;
      case 'right':
        tooltipStyle.top = Math.max(12, Math.min(rect.top + rect.height / 2 - 90, vh - 220));
        tooltipStyle.left = Math.min(rect.right + pad, vw - 340);
        break;
    }
  } else {
    tooltipStyle.top = '50%';
    tooltipStyle.left = '50%';
    tooltipStyle.transform = 'translate(-50%, -50%)';
  }

  return (
    <>
      {/* Backdrop overlay — click to skip */}
      <div
        className="fixed inset-0 z-[9997]"
        onClick={skipTour}
        style={{ cursor: 'pointer' }}
      />

      {/* Spotlight cutout via box-shadow */}
      <div style={spotlightStyle} />

      {/* Tooltip */}
      <div style={tooltipStyle}>
        <div className="bg-zinc-900 border border-zinc-700 rounded-2xl p-5 shadow-2xl w-[320px] space-y-3">
          <div>
            <h3 className="text-sm font-black text-white tracking-tight">
              {t(currentStepDef.titleKey)}
            </h3>
            <p className="text-xs text-zinc-400 mt-1 leading-relaxed">
              {t(currentStepDef.descriptionKey)}
            </p>
          </div>

          {/* Progress */}
          <div className="space-y-1">
            <div className="h-1 bg-zinc-800 rounded-full overflow-hidden">
              <div
                className="h-full bg-yellow-500 rounded-full"
                style={{ width: `${progress}%`, transition: 'width 0.25s ease' }}
              />
            </div>
            <p className="text-[10px] text-zinc-600 font-bold uppercase tracking-widest">
              {state.currentStep + 1} {t('onboarding.step_of')} {totalSteps}
            </p>
          </div>

          {/* Nav */}
          <div className="flex items-center justify-between">
            <button
              onClick={skipTour}
              className="text-[10px] text-zinc-600 hover:text-zinc-400 font-bold uppercase tracking-widest flex items-center gap-1 transition-colors"
            >
              <SkipForward className="w-3 h-3" /> {t('onboarding.skip')}
            </button>
            <div className="flex items-center gap-2">
              {state.currentStep > 0 && (
                <button
                  onClick={prevStep}
                  className="px-3 py-1.5 text-xs font-bold text-zinc-400 hover:text-white bg-zinc-800 rounded-lg transition-colors flex items-center gap-1"
                >
                  <ChevronLeft className="w-3 h-3" /> {t('onboarding.back')}
                </button>
              )}
              <button
                onClick={isLastStep ? finishTour : nextStep}
                className="px-4 py-1.5 text-xs font-black text-black bg-yellow-500 rounded-lg hover:bg-yellow-400 transition-colors flex items-center gap-1 uppercase tracking-wider"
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
