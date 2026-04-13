import React from 'react';
import { motion } from 'motion/react';
import { Check, ChevronRight, ChevronLeft, ArrowRight } from 'lucide-react';
import { cn } from '../../../../lib/utils';

/* ─── Progress indicator ─── */
export function ProgressIndicator({ current, steps }: { current: number; steps: string[] }) {
  const progress = Math.min(current / (steps.length - 1), 1) * 100;

  return (
    <div className="space-y-2">
      {/* Mobile: slim bar */}
      <div className="sm:hidden">
        <div className="flex items-center justify-between mb-1.5">
          <span className="text-[10px] font-black uppercase tracking-widest text-zinc-400">
            Step {Math.min(current + 1, steps.length)} of {steps.length}
          </span>
          <span className="text-[10px] font-bold text-yellow-500">
            {current < steps.length ? steps[current] : 'Done'}
          </span>
        </div>
        <div className="h-1 bg-zinc-800 rounded-full overflow-hidden">
          <motion.div
            className="h-full bg-gradient-to-r from-yellow-500 to-yellow-400 rounded-full"
            initial={{ width: 0 }}
            animate={{ width: `${progress}%` }}
            transition={{ duration: 0.4, ease: 'easeOut' }}
          />
        </div>
      </div>

      {/* Desktop: step labels */}
      <div className="hidden sm:flex items-center gap-1">
        {steps.map((step, i) => {
          const isDone = i < current;
          const isCurrent = i === current;
          return (
            <React.Fragment key={i}>
              <div className={cn(
                'flex items-center gap-1.5 px-3 py-2 rounded-lg text-[10px] font-bold uppercase tracking-widest transition-all',
                isCurrent && 'bg-yellow-500 text-black',
                isDone && 'bg-emerald-500/10 text-emerald-400',
                !isCurrent && !isDone && 'bg-zinc-800/50 text-zinc-500',
              )}>
                {isDone ? <Check className="w-3 h-3" /> : <span>{i + 1}.</span>}
                <span>{step}</span>
              </div>
              {i < steps.length - 1 && (
                <ChevronRight className={cn('w-3 h-3 shrink-0', isDone ? 'text-emerald-500/40' : 'text-zinc-700')} />
              )}
            </React.Fragment>
          );
        })}
      </div>
    </div>
  );
}

/* ─── Step header ─── */
export function StepHeader({ number, title, subtitle }: { number: number; title: string; subtitle: string }) {
  return (
    <div className="text-center space-y-1">
      <h4 className="text-lg font-black text-white uppercase italic tracking-tight">
        {title}
      </h4>
      <p className="text-sm text-zinc-400 max-w-md mx-auto leading-relaxed">{subtitle}</p>
    </div>
  );
}

/* ─── Step navigation ─── */
export function StepNav({
  onBack, onNext, backLabel, nextLabel, nextDisabled,
}: {
  onBack: () => void;
  onNext: () => void;
  backLabel?: string;
  nextLabel?: string;
  nextDisabled?: boolean;
}) {
  return (
    <div className="pt-3 flex justify-center gap-3">
      <motion.button
        whileTap={{ scale: 0.97 }}
        onClick={onBack}
        className="px-5 py-2.5 rounded-xl text-xs font-bold uppercase tracking-widest bg-zinc-800/60 text-zinc-300 hover:bg-zinc-700 border border-zinc-700/60 flex items-center gap-1.5 transition-all"
      >
        <ChevronLeft className="w-3 h-3" /> {backLabel || 'Back'}
      </motion.button>
      <motion.button
        whileTap={{ scale: 0.97 }}
        onClick={onNext}
        disabled={nextDisabled}
        className={cn(
          'px-5 py-2.5 rounded-xl text-xs font-black uppercase tracking-widest flex items-center gap-1.5 transition-all',
          'bg-yellow-500 text-black hover:bg-yellow-400 shadow-lg shadow-yellow-500/10',
          'disabled:opacity-40 disabled:cursor-not-allowed disabled:shadow-none',
        )}
      >
        {nextLabel || 'Continue'} <ArrowRight className="w-3 h-3" />
      </motion.button>
    </div>
  );
}

/* ─── Summary row ─── */
export function SummaryRow({
  icon, label, value, valueClass,
}: {
  icon: React.ReactNode;
  label: string;
  value: string;
  valueClass?: string;
}) {
  return (
    <div className="flex items-center justify-between py-1.5">
      <span className="flex items-center gap-2 text-sm text-zinc-400">
        <span className="text-zinc-500">{icon}</span>
        {label}
      </span>
      <span className={cn('text-sm font-bold', valueClass || 'text-white')}>{value}</span>
    </div>
  );
}
