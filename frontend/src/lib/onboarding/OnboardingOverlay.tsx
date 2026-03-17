import React, { useEffect, useState, useRef } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { useOnboarding } from './useOnboarding';
import { useLanguage } from '../LanguageContext';
import { ChevronRight, ChevronLeft, X, Sparkles, ArrowRight, SkipForward } from 'lucide-react';

interface TargetRect {
  top: number;
  left: number;
  width: number;
  height: number;
}

/**
 * OnboardingOverlay
 *
 * Renders:
 * 1. A welcome modal when showWelcome is true
 * 2. A spotlight overlay + tooltip card when a tour step is active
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
  const [targetRect, setTargetRect] = useState<TargetRect | null>(null);
  const overlayRef = useRef<HTMLDivElement>(null);

  // Find and track the target element position
  useEffect(() => {
    if (!isActive || !currentStepDef) {
      setTargetRect(null);
      return;
    }

    const findTarget = () => {
      const el = document.querySelector(currentStepDef.targetSelector);
      if (el) {
        const rect = el.getBoundingClientRect();
        setTargetRect({
          top: rect.top + window.scrollY,
          left: rect.left + window.scrollX,
          width: rect.width,
          height: rect.height,
        });
        // Scroll element into view
        el.scrollIntoView({ behavior: 'smooth', block: 'center' });
      } else {
        setTargetRect(null);
      }
    };

    // Allow DOM to settle after tab/nav changes
    const timer = setTimeout(findTarget, 300);
    window.addEventListener('resize', findTarget);
    window.addEventListener('scroll', findTarget, true);
    return () => {
      clearTimeout(timer);
      window.removeEventListener('resize', findTarget);
      window.removeEventListener('scroll', findTarget, true);
    };
  }, [isActive, currentStepDef]);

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
            {/* Icon */}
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

  // Compute tooltip position
  const tooltipStyle: React.CSSProperties = {};
  const padding = 12;
  if (targetRect) {
    switch (currentStepDef.placement) {
      case 'bottom':
        tooltipStyle.top = targetRect.top + targetRect.height + padding;
        tooltipStyle.left = targetRect.left + targetRect.width / 2;
        tooltipStyle.transform = 'translateX(-50%)';
        break;
      case 'top':
        tooltipStyle.top = targetRect.top - padding;
        tooltipStyle.left = targetRect.left + targetRect.width / 2;
        tooltipStyle.transform = 'translate(-50%, -100%)';
        break;
      case 'left':
        tooltipStyle.top = targetRect.top + targetRect.height / 2;
        tooltipStyle.left = targetRect.left - padding;
        tooltipStyle.transform = 'translate(-100%, -50%)';
        break;
      case 'right':
        tooltipStyle.top = targetRect.top + targetRect.height / 2;
        tooltipStyle.left = targetRect.left + targetRect.width + padding;
        tooltipStyle.transform = 'translateY(-50%)';
        break;
    }
  } else {
    // Fallback: center
    tooltipStyle.top = '50%';
    tooltipStyle.left = '50%';
    tooltipStyle.transform = 'translate(-50%, -50%)';
  }

  return (
    <div ref={overlayRef} className="fixed inset-0 z-[9999] pointer-events-none">
      {/* Dark backdrop with spotlight cutout */}
      <svg className="absolute inset-0 w-full h-full pointer-events-auto" style={{ zIndex: 1 }}>
        <defs>
          <mask id="onboarding-spotlight">
            <rect x="0" y="0" width="100%" height="100%" fill="white" />
            {targetRect && (
              <rect
                x={targetRect.left - 6}
                y={targetRect.top - 6}
                width={targetRect.width + 12}
                height={targetRect.height + 12}
                rx="12"
                fill="black"
              />
            )}
          </mask>
        </defs>
        <rect
          x="0" y="0"
          width="100%" height="100%"
          fill="rgba(0,0,0,0.65)"
          mask="url(#onboarding-spotlight)"
          onClick={skipTour}
        />
      </svg>

      {/* Highlight ring around target */}
      {targetRect && (
        <div
          className="absolute border-2 border-yellow-500/60 rounded-xl pointer-events-none animate-pulse"
          style={{
            top: targetRect.top - 6,
            left: targetRect.left - 6,
            width: targetRect.width + 12,
            height: targetRect.height + 12,
            zIndex: 2,
          }}
        />
      )}

      {/* Tooltip card */}
      <motion.div
        key={currentStepDef.id}
        initial={{ opacity: 0, scale: 0.95 }}
        animate={{ opacity: 1, scale: 1 }}
        transition={{ duration: 0.2 }}
        className="absolute pointer-events-auto"
        style={{ ...tooltipStyle, zIndex: 3, maxWidth: '340px' }}
      >
        <div className="bg-zinc-900 border border-zinc-700 rounded-2xl p-5 shadow-2xl space-y-4">
          {/* Step title */}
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
                initial={{ width: 0 }}
                animate={{ width: `${progress}%` }}
                transition={{ duration: 0.3 }}
              />
            </div>
            <p className="text-[10px] text-zinc-600 font-bold uppercase tracking-widest">
              {state.currentStep + 1} {t('onboarding.step_of')} {totalSteps}
            </p>
          </div>

          {/* Navigation buttons */}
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
    </div>
  );
}
