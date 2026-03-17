import React, { useEffect, useState, useRef, useCallback } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { useOnboarding } from './useOnboarding';
import { useLanguage } from '../LanguageContext';
import { ChevronRight, ChevronLeft, X, Sparkles, ArrowRight, SkipForward } from 'lucide-react';

interface ViewportRect {
  top: number;
  left: number;
  width: number;
  height: number;
}

/**
 * OnboardingOverlay — Performance-optimized version.
 *
 * Key fixes:
 * - Uses viewport-relative (fixed) coordinates, not page-absolute ones
 * - scrollIntoView only fires once per step change, not on scroll
 * - Resize tracking is debounced (200ms)
 * - No scroll listener at all — the overlay is fixed, so viewport coords stay valid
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
  const [rect, setRect] = useState<ViewportRect | null>(null);
  const stepIdRef = useRef<string>('');
  const rafRef = useRef<number>(0);

  // Measure the target element in viewport coords (getBoundingClientRect = viewport-relative)
  const measure = useCallback(() => {
    if (!currentStepDef) { setRect(null); return; }
    const el = document.querySelector(currentStepDef.targetSelector);
    if (!el) { setRect(null); return; }
    const r = el.getBoundingClientRect();
    setRect({ top: r.top, left: r.left, width: r.width, height: r.height });
  }, [currentStepDef]);

  // When step changes: scroll target into view ONCE, then measure after scroll settles
  useEffect(() => {
    if (!isActive || !currentStepDef) { setRect(null); return; }

    // Only scroll when the step ID actually changed
    const id = currentStepDef.id;
    if (id !== stepIdRef.current) {
      stepIdRef.current = id;
      // Wait for DOM to settle (tab switch, lazy render, etc.)
      const scrollTimer = setTimeout(() => {
        const el = document.querySelector(currentStepDef.targetSelector);
        if (el) {
          el.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
          // Measure after scroll animation finishes (~400ms)
          setTimeout(measure, 450);
        } else {
          setRect(null);
        }
      }, 200);
      return () => clearTimeout(scrollTimer);
    }

    // If step didn't change but component re-rendered, just measure
    measure();
  }, [isActive, currentStepDef, measure]);

  // Debounced resize handler — no scroll handler needed since overlay is fixed
  useEffect(() => {
    if (!isActive) return;
    let resizeTimer: ReturnType<typeof setTimeout>;
    const onResize = () => {
      clearTimeout(resizeTimer);
      resizeTimer = setTimeout(measure, 200);
    };
    window.addEventListener('resize', onResize);
    return () => {
      window.removeEventListener('resize', onResize);
      clearTimeout(resizeTimer);
    };
  }, [isActive, measure]);

  // Also re-measure on scroll (debounced, 100ms) since fixed overlay rects change with scroll
  useEffect(() => {
    if (!isActive) return;
    let scrollTimer: ReturnType<typeof setTimeout>;
    const onScroll = () => {
      clearTimeout(scrollTimer);
      scrollTimer = setTimeout(measure, 100);
    };
    window.addEventListener('scroll', onScroll, true);
    return () => {
      window.removeEventListener('scroll', onScroll, true);
      clearTimeout(scrollTimer);
    };
  }, [isActive, measure]);

  const isLastStep = state.currentStep >= totalSteps - 1;
  const progress = totalSteps > 0 ? ((state.currentStep + 1) / totalSteps) * 100 : 0;

  // ─── Welcome Modal ───
  if (showWelcome) {
    return (
      <AnimatePresence>
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          className="fixed inset-0 z-[9999] flex items-center justify-center bg-black/70 backdrop-blur-sm"
          onClick={dismissWelcome}
        >
          <motion.div
            initial={{ scale: 0.9, opacity: 0, y: 20 }}
            animate={{ scale: 1, opacity: 1, y: 0 }}
            transition={{ type: 'spring', duration: 0.5 }}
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
          </motion.div>
        </motion.div>
      </AnimatePresence>
    );
  }

  // ─── Tour Overlay ───
  if (!isActive || !currentStepDef) return null;

  // Tooltip position — viewport-relative, matching the fixed overlay
  const tooltipStyle: React.CSSProperties = { position: 'fixed' };
  const pad = 14;
  if (rect) {
    switch (currentStepDef.placement) {
      case 'bottom':
        tooltipStyle.top = rect.top + rect.height + pad;
        tooltipStyle.left = Math.max(16, Math.min(rect.left + rect.width / 2, window.innerWidth - 180));
        tooltipStyle.transform = 'translateX(-50%)';
        break;
      case 'top':
        tooltipStyle.top = rect.top - pad;
        tooltipStyle.left = Math.max(16, Math.min(rect.left + rect.width / 2, window.innerWidth - 180));
        tooltipStyle.transform = 'translate(-50%, -100%)';
        break;
      case 'left':
        tooltipStyle.top = rect.top + rect.height / 2;
        tooltipStyle.left = rect.left - pad;
        tooltipStyle.transform = 'translate(-100%, -50%)';
        break;
      case 'right':
        tooltipStyle.top = rect.top + rect.height / 2;
        tooltipStyle.left = rect.left + rect.width + pad;
        tooltipStyle.transform = 'translateY(-50%)';
        break;
    }
  } else {
    // Fallback: center of viewport
    tooltipStyle.top = '50%';
    tooltipStyle.left = '50%';
    tooltipStyle.transform = 'translate(-50%, -50%)';
  }

  return (
    <div className="fixed inset-0 z-[9999]" style={{ pointerEvents: 'none' }}>
      {/* Dark backdrop with SVG spotlight cutout — uses viewport coords */}
      <svg
        className="fixed inset-0 w-full h-full"
        style={{ pointerEvents: 'auto', zIndex: 1 }}
        viewBox={`0 0 ${typeof window !== 'undefined' ? window.innerWidth : 1920} ${typeof window !== 'undefined' ? window.innerHeight : 1080}`}
        preserveAspectRatio="none"
      >
        <defs>
          <mask id="onboarding-mask">
            <rect width="100%" height="100%" fill="white" />
            {rect && (
              <rect
                x={rect.left - 8}
                y={rect.top - 8}
                width={rect.width + 16}
                height={rect.height + 16}
                rx="14"
                fill="black"
              />
            )}
          </mask>
        </defs>
        <rect
          width="100%"
          height="100%"
          fill="rgba(0,0,0,0.6)"
          mask="url(#onboarding-mask)"
          onClick={skipTour}
        />
      </svg>

      {/* Highlight ring around target — static, no animate-pulse */}
      {rect && (
        <div
          className="fixed border-2 border-yellow-500/50 rounded-2xl"
          style={{
            top: rect.top - 8,
            left: rect.left - 8,
            width: rect.width + 16,
            height: rect.height + 16,
            zIndex: 2,
            pointerEvents: 'none',
            boxShadow: '0 0 0 4px rgba(234,179,8,0.1)',
          }}
        />
      )}

      {/* Tooltip card */}
      <AnimatePresence mode="wait">
        <motion.div
          key={currentStepDef.id}
          initial={{ opacity: 0, y: 6 }}
          animate={{ opacity: 1, y: 0 }}
          exit={{ opacity: 0, y: -4 }}
          transition={{ duration: 0.18 }}
          style={{ ...tooltipStyle, zIndex: 3, maxWidth: '340px', pointerEvents: 'auto' }}
        >
          <div className="bg-zinc-900 border border-zinc-700 rounded-2xl p-5 shadow-2xl space-y-4">
            {/* Title + description */}
            <div>
              <h3 className="text-sm font-black text-white tracking-tight">
                {t(currentStepDef.titleKey)}
              </h3>
              <p className="text-xs text-zinc-400 mt-1 leading-relaxed">
                {t(currentStepDef.descriptionKey)}
              </p>
            </div>

            {/* Progress bar */}
            <div className="space-y-1">
              <div className="h-1 bg-zinc-800 rounded-full overflow-hidden">
                <motion.div
                  className="h-full bg-yellow-500 rounded-full"
                  initial={false}
                  animate={{ width: `${progress}%` }}
                  transition={{ duration: 0.25 }}
                />
              </div>
              <p className="text-[10px] text-zinc-600 font-bold uppercase tracking-widest">
                {state.currentStep + 1} {t('onboarding.step_of')} {totalSteps}
              </p>
            </div>

            {/* Navigation */}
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
                    className="px-3 py-1.5 text-xs font-bold text-zinc-400 hover:text-white bg-zinc-800 rounded-lg transition-all flex items-center gap-1"
                  >
                    <ChevronLeft className="w-3 h-3" /> {t('onboarding.back')}
                  </button>
                )}
                <button
                  onClick={isLastStep ? finishTour : nextStep}
                  className="px-4 py-1.5 text-xs font-black text-black bg-yellow-500 rounded-lg hover:bg-yellow-400 transition-all flex items-center gap-1 uppercase tracking-wider"
                >
                  {isLastStep ? t('onboarding.finish') : t('onboarding.next')} <ChevronRight className="w-3 h-3" />
                </button>
              </div>
            </div>
          </div>
        </motion.div>
      </AnimatePresence>
    </div>
  );
}
