import { useRef, useState } from 'react';
import { useLanguage } from '../../../lib/LanguageContext';
import { api } from '../../../lib/api';
import { useStepNavigation } from '../../../hooks/useStepNavigation';
import type { UniformRequestDto, UniformRequestDraftBody } from '../../../lib/api/uniform';
import { Step1Shipping } from './steps/Step1Shipping';
import { Step2Branding } from './steps/Step2Branding';
import { Step3Design } from './steps/Step3Design';
import { Step4Roster } from './steps/Step4Roster';

interface WizardProps {
  initialDraft: UniformRequestDto;
  teamLogoUrl: string | null;
  onSubmitted: (req: UniformRequestDto) => void;
}

export function UniformWizard({ initialDraft, teamLogoUrl, onSubmitted }: WizardProps) {
  const { t } = useLanguage();
  const { step, next, prev, isFirst, isLast } = useStepNavigation(4);
  const [draft, setDraft] = useState<UniformRequestDto>(initialDraft);
  const [savingState, setSavingState] = useState<'idle' | 'saving' | 'saved'>('idle');
  const debounce = useRef<number | null>(null);

  const patch = (delta: UniformRequestDraftBody) => {
    setDraft((d) => ({ ...d, ...delta }) as UniformRequestDto);
    if (debounce.current) window.clearTimeout(debounce.current);
    setSavingState('saving');
    debounce.current = window.setTimeout(async () => {
      try {
        const saved = await api.uniforms.saveDraft(draft.id, delta);
        setDraft(saved);
        setSavingState('saved');
      } catch {
        setSavingState('idle');
      }
    }, 800);
  };

  const reload = async () => {
    try {
      const fresh = await api.uniforms.get(draft.id);
      setDraft(fresh);
    } catch {
      /* no-op */
    }
  };

  const submit = async () => {
    const submitted = await api.uniforms.submit(draft.id);
    onSubmitted(submitted);
  };

  const progress = ((step + 1) / 4) * 100;

  return (
    <div className="max-w-2xl mx-auto p-4">
      <div className="mb-4">
        <div className="flex justify-between text-xs text-zinc-400 mb-1">
          <span>
            {t('uniform.wizard.step_of')
              .replace('{current}', String(step + 1))
              .replace('{total}', '4')}
          </span>
          <span>
            {savingState === 'saving'
              ? t('uniform.wizard.saving')
              : savingState === 'saved'
                ? t('uniform.wizard.saved')
                : ''}
          </span>
        </div>
        <div className="h-2 rounded-full bg-zinc-900/60 overflow-hidden">
          <div
            className="h-full bg-yellow-500 transition-all"
            style={{ width: `${progress}%` }}
          />
        </div>
      </div>

      {step === 0 && <Step1Shipping draft={draft} patch={patch} errors={{}} />}
      {step === 1 && (
        <Step2Branding draft={draft} patch={patch} teamLogoUrl={teamLogoUrl} reload={reload} />
      )}
      {step === 2 && <Step3Design draft={draft} patch={patch} reload={reload} />}
      {step === 3 && <Step4Roster draft={draft} patch={patch} />}

      <div className="mt-6 flex justify-between">
        <button
          type="button"
          disabled={isFirst}
          onClick={prev}
          className="px-4 py-2 rounded-md border border-zinc-800 disabled:opacity-30"
        >
          {t('uniform.wizard.back')}
        </button>
        {isLast ? (
          <button
            type="button"
            onClick={submit}
            className="px-4 py-2 rounded-md bg-yellow-500 text-on-accent font-bold"
          >
            {t('uniform.wizard.submit')}
          </button>
        ) : (
          <button
            type="button"
            onClick={next}
            className="px-4 py-2 rounded-md bg-yellow-500 text-on-accent font-bold"
          >
            {t('uniform.wizard.next')}
          </button>
        )}
      </div>
    </div>
  );
}
