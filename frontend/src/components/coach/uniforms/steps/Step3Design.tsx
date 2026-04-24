import { useEffect, useState } from 'react';
import { useLanguage } from '../../../../lib/LanguageContext';
import { api } from '../../../../lib/api';
import type {
  UniformRequestDto,
  UniformRequestDraftBody,
  UniformTemplateDto,
} from '../../../../lib/api/uniform';
import { estimateInHandRange, formatDateRange } from '../../../../lib/dateUtils';
import { LogoUploader } from '../LogoUploader';

const FONTS = ['BEBAS', 'BLOCK', 'GRAVITY', 'GRID', 'LEAGUE', 'ONRAMP', 'SUPERSTAR'] as const;

interface Step3Props {
  draft: UniformRequestDto;
  patch: (delta: UniformRequestDraftBody) => void;
  reload: () => void;
}

export function Step3Design({ draft, patch, reload }: Step3Props) {
  const { t, language } = useLanguage();
  const [templates, setTemplates] = useState<UniformTemplateDto[]>([]);

  useEffect(() => {
    api.uniforms.listTemplates().then(setTemplates).catch(() => setTemplates([]));
  }, []);

  const path = draft.designPath ?? 'STANDARD';
  const range = estimateInHandRange(new Date(), path);
  const firstEvent = draft.firstEventDate ? new Date(draft.firstEventDate) : null;
  const eventBeforeInHand = firstEvent && firstEvent < range.start;
  const designRefs = draft.files?.filter((f) => f.kind === 'DESIGN_REFERENCE') ?? [];
  const locale = language === 'fr' ? 'fr-CA' : 'en-CA';
  const [startStr, endStr] = formatDateRange(range.start, range.end, locale).split(' \u2013 ');

  return (
    <div className="space-y-6">
      <h2 className="font-black uppercase italic tracking-tighter text-2xl">{t('uniform.step3.title')}</h2>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3" role="radiogroup">
        {(['STANDARD', 'CUSTOM'] as const).map((p) => (
          <button
            key={p}
            type="button"
            role="radio"
            aria-checked={path === p}
            onClick={() => patch({ designPath: p })}
            className={`rounded-lg border-2 p-4 text-left transition ${path === p ? 'border-yellow-500 bg-yellow-500/5' : 'border-zinc-800 bg-zinc-900/40'}`}
          >
            <div className="font-bold">{t(`uniform.step3.path.${p.toLowerCase()}`)}</div>
            <div className="text-xs text-zinc-400 mt-1">
              {t(`uniform.step3.path.${p.toLowerCase()}.hint`)}
            </div>
          </button>
        ))}
      </div>

      <div className="rounded-lg bg-zinc-900/40 border border-zinc-800/50 p-3">
        <p className="text-sm">
          {t('uniform.step3.in_hand').replace('{start}', startStr).replace('{end}', endStr)}
        </p>
        {eventBeforeInHand && (
          <p className="mt-2 text-xs text-amber-400">{t('uniform.step3.warning_event_before')}</p>
        )}
      </div>

      {path === 'STANDARD' && templates.length > 0 && (
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3" role="radiogroup">
          {templates.map((tpl) => {
            const selected = draft.templateId === tpl.id;
            return (
              <button
                key={tpl.id}
                type="button"
                role="radio"
                aria-checked={selected}
                onClick={() => patch({ templateId: tpl.id })}
                className={`rounded-lg border-2 overflow-hidden transition ${selected ? 'border-yellow-500' : 'border-zinc-800'}`}
              >
                <img src={tpl.previewUrl} alt={tpl.displayName} className="w-full aspect-square object-cover" />
                <div className="p-2 text-xs">{tpl.displayName}</div>
              </button>
            );
          })}
        </div>
      )}

      {path === 'CUSTOM' && (
        <div className="space-y-3">
          <p className="text-sm text-zinc-300">{t('uniform.step3.inspiration')}</p>
          {designRefs.map((f) => (
            <LogoUploader
              key={f.id}
              requestId={draft.id}
              existingFile={f}
              kind="DESIGN_REFERENCE"
              onUploaded={reload}
              onRemoved={reload}
            />
          ))}
          <LogoUploader requestId={draft.id} kind="DESIGN_REFERENCE" onUploaded={reload} />
        </div>
      )}

      <label className="block">
        <span className="text-sm text-zinc-300">{t('uniform.step3.font')} *</span>
        <select
          value={draft.fontChoice ?? ''}
          onChange={(e) => patch({ fontChoice: e.target.value })}
          className="mt-1 w-full rounded-md bg-zinc-900/40 border border-zinc-800 px-3 py-2"
        >
          <option value="">{'\u2013'}</option>
          {FONTS.map((f) => (
            <option key={f} value={f}>{f}</option>
          ))}
        </select>
      </label>

      <label className="flex items-center gap-2">
        <input
          type="checkbox"
          checked={!!draft.namesOnBack}
          onChange={(e) => patch({ namesOnBack: e.target.checked })}
        />
        <span className="text-sm">{t('uniform.step3.names_on_back')}</span>
      </label>

      <label className="block">
        <span className="text-sm text-zinc-300">{t('uniform.step3.design_notes')}</span>
        <textarea
          rows={3}
          value={draft.designNotes ?? ''}
          onChange={(e) => patch({ designNotes: e.target.value })}
          className="mt-1 w-full rounded-md bg-zinc-900/40 border border-zinc-800 px-3 py-2"
        />
      </label>
    </div>
  );
}
