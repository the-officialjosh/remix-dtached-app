import { useLanguage } from '../../../../lib/LanguageContext';
import type { UniformRequestDto, UniformRequestDraftBody } from '../../../../lib/api/uniform';

interface Step1Props {
  draft: UniformRequestDto;
  patch: (delta: UniformRequestDraftBody) => void;
  errors: Partial<Record<keyof UniformRequestDraftBody, string>>;
}

const PROVINCES = ['AB', 'BC', 'MB', 'NB', 'NL', 'NS', 'NT', 'NU', 'ON', 'PE', 'QC', 'SK', 'YT'];

export function Step1Shipping({ draft, patch, errors }: Step1Props) {
  const { t } = useLanguage();
  return (
    <div className="space-y-4">
      <h2 className="font-black uppercase italic tracking-tighter text-2xl">{t('uniform.step1.title')}</h2>

      <label className="block">
        <span className="text-sm text-zinc-300">{t('uniform.step1.shipping.street')} *</span>
        <input
          type="text"
          value={draft.shippingStreet ?? ''}
          onChange={(e) => patch({ shippingStreet: e.target.value })}
          className="mt-1 w-full rounded-md bg-zinc-900/40 border border-zinc-800 px-3 py-2"
        />
        {errors.shippingStreet && <p className="mt-1 text-xs text-red-400">{errors.shippingStreet}</p>}
      </label>

      <label className="block">
        <span className="text-sm text-zinc-300">{t('uniform.step1.shipping.apt')}</span>
        <input
          type="text"
          value={draft.shippingApt ?? ''}
          onChange={(e) => patch({ shippingApt: e.target.value })}
          className="mt-1 w-full rounded-md bg-zinc-900/40 border border-zinc-800 px-3 py-2"
        />
      </label>

      <div className="grid grid-cols-2 gap-3">
        <label className="block">
          <span className="text-sm text-zinc-300">{t('uniform.step1.shipping.city')} *</span>
          <input
            type="text"
            value={draft.shippingCity ?? ''}
            onChange={(e) => patch({ shippingCity: e.target.value })}
            className="mt-1 w-full rounded-md bg-zinc-900/40 border border-zinc-800 px-3 py-2"
          />
        </label>
        <label className="block">
          <span className="text-sm text-zinc-300">{t('uniform.step1.shipping.province')} *</span>
          <select
            value={draft.shippingProvince ?? ''}
            onChange={(e) => patch({ shippingProvince: e.target.value })}
            className="mt-1 w-full rounded-md bg-zinc-900/40 border border-zinc-800 px-3 py-2"
          >
            <option value="">{'\u2013'}</option>
            {PROVINCES.map((p) => <option key={p} value={p}>{p}</option>)}
          </select>
        </label>
      </div>

      <label className="block">
        <span className="text-sm text-zinc-300">{t('uniform.step1.shipping.postal')} *</span>
        <input
          type="text"
          value={draft.shippingPostal ?? ''}
          onChange={(e) => patch({ shippingPostal: e.target.value })}
          className="mt-1 w-full rounded-md bg-zinc-900/40 border border-zinc-800 px-3 py-2"
        />
      </label>

      <label className="block">
        <span className="text-sm text-zinc-300">{t('uniform.step1.first_event')} *</span>
        <input
          type="date"
          value={draft.firstEventDate ?? ''}
          onChange={(e) => patch({ firstEventDate: e.target.value })}
          className="mt-1 w-full rounded-md bg-zinc-900/40 border border-zinc-800 px-3 py-2"
        />
      </label>
    </div>
  );
}
