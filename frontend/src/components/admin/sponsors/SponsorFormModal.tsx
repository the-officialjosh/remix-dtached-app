import { useEffect, useState } from 'react';
import { Modal } from '../../shared/Modal';
import { LoadingSpinner } from '../../shared/LoadingSpinner';
import { ErrorBanner } from '../../shared/ErrorBanner';
import { useLanguage } from '../../../lib/LanguageContext';
import { api } from '../../../lib/api';
import type { Sponsor, SponsorCreateInput } from '../../../types/sponsor';

interface SponsorFormModalProps {
  open: boolean;
  sponsor: Sponsor | null;
  onClose: () => void;
  onSaved: () => void;
}

interface FormState {
  name: string;
  logoUrl: string;
  websiteUrl: string;
  description: string;
  isActive: boolean;
}

const EMPTY_FORM: FormState = {
  name: '',
  logoUrl: '',
  websiteUrl: '',
  description: '',
  isActive: true,
};

const URL_PATTERN = /^https?:\/\/.+/;

export default function SponsorFormModal({ open, sponsor, onClose, onSaved }: SponsorFormModalProps) {
  const { t } = useLanguage();
  const [form, setForm] = useState<FormState>(EMPTY_FORM);
  const [fieldErrors, setFieldErrors] = useState<Partial<Record<keyof FormState, string>>>({});
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  // Reset form whenever the modal opens — prefill from sponsor if editing,
  // otherwise start blank. This also clears stale state from a previous edit.
  useEffect(() => {
    if (!open) return;
    if (sponsor) {
      setForm({
        name: sponsor.name ?? '',
        logoUrl: sponsor.logoUrl ?? '',
        websiteUrl: sponsor.websiteUrl ?? '',
        description: sponsor.description ?? '',
        isActive: sponsor.isActive,
      });
    } else {
      setForm(EMPTY_FORM);
    }
    setFieldErrors({});
    setSubmitError(null);
    setSaving(false);
  }, [open, sponsor]);

  const update = <K extends keyof FormState>(key: K, value: FormState[K]) => {
    setForm((prev) => ({ ...prev, [key]: value }));
  };

  const validate = (): boolean => {
    const next: Partial<Record<keyof FormState, string>> = {};
    if (!form.name.trim()) {
      next.name = t('admin.sponsors.form.errors.name_required');
    }
    if (form.logoUrl.trim() && !URL_PATTERN.test(form.logoUrl.trim())) {
      next.logoUrl = t('admin.sponsors.form.errors.url_invalid');
    }
    if (form.websiteUrl.trim() && !URL_PATTERN.test(form.websiteUrl.trim())) {
      next.websiteUrl = t('admin.sponsors.form.errors.url_invalid');
    }
    setFieldErrors(next);
    return Object.keys(next).length === 0;
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!validate() || saving) return;

    const body: SponsorCreateInput = {
      name: form.name.trim(),
      logoUrl: form.logoUrl.trim() || undefined,
      websiteUrl: form.websiteUrl.trim() || undefined,
      description: form.description.trim() || undefined,
      isActive: form.isActive,
    };

    setSaving(true);
    setSubmitError(null);
    try {
      if (sponsor) {
        await api.admin.updateSponsor(sponsor.id, body);
      } else {
        await api.admin.createSponsor(body);
      }
      onSaved();
    } catch (err) {
      const message = err instanceof Error ? err.message : t('admin.sponsors.save_error');
      setSubmitError(message);
      setSaving(false);
    }
  };

  const title = sponsor ? t('admin.sponsors.edit') : t('admin.sponsors.new');

  return (
    <Modal open={open} onClose={onClose} size="md">
      <form onSubmit={handleSubmit} className="p-6 lg:p-8 space-y-5">
        <div>
          <h2 className="text-xl lg:text-2xl font-black uppercase italic tracking-tighter text-white">
            {title}
          </h2>
        </div>

        {submitError && <ErrorBanner message={submitError} />}

        <div className="space-y-1.5">
          <label htmlFor="sponsor-name" className="block text-[10px] font-bold uppercase tracking-widest text-zinc-500">
            {t('admin.sponsors.form.name')}
          </label>
          <input
            id="sponsor-name"
            type="text"
            value={form.name}
            onChange={(e) => update('name', e.target.value)}
            placeholder={t('admin.sponsors.form.name_placeholder')}
            className="w-full bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-lg px-3 py-2.5 text-sm text-white placeholder:text-zinc-600 focus:border-yellow-500/50 focus:outline-none"
            maxLength={255}
            required
          />
          {fieldErrors.name && <p className="text-xs text-red-400">{fieldErrors.name}</p>}
        </div>

        <div className="space-y-1.5">
          <label htmlFor="sponsor-logo" className="block text-[10px] font-bold uppercase tracking-widest text-zinc-500">
            {t('admin.sponsors.form.logo_url')}
          </label>
          <input
            id="sponsor-logo"
            type="url"
            value={form.logoUrl}
            onChange={(e) => update('logoUrl', e.target.value)}
            placeholder={t('admin.sponsors.form.logo_url_placeholder')}
            className="w-full bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-lg px-3 py-2.5 text-sm text-white placeholder:text-zinc-600 focus:border-yellow-500/50 focus:outline-none"
            maxLength={1024}
          />
          {fieldErrors.logoUrl && <p className="text-xs text-red-400">{fieldErrors.logoUrl}</p>}
        </div>

        <div className="space-y-1.5">
          <label htmlFor="sponsor-website" className="block text-[10px] font-bold uppercase tracking-widest text-zinc-500">
            {t('admin.sponsors.form.website_url')}
          </label>
          <input
            id="sponsor-website"
            type="url"
            value={form.websiteUrl}
            onChange={(e) => update('websiteUrl', e.target.value)}
            placeholder={t('admin.sponsors.form.website_url_placeholder')}
            className="w-full bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-lg px-3 py-2.5 text-sm text-white placeholder:text-zinc-600 focus:border-yellow-500/50 focus:outline-none"
            maxLength={1024}
          />
          {fieldErrors.websiteUrl && <p className="text-xs text-red-400">{fieldErrors.websiteUrl}</p>}
        </div>

        <div className="space-y-1.5">
          <label htmlFor="sponsor-description" className="block text-[10px] font-bold uppercase tracking-widest text-zinc-500">
            {t('admin.sponsors.form.description')}
          </label>
          <textarea
            id="sponsor-description"
            value={form.description}
            onChange={(e) => update('description', e.target.value)}
            placeholder={t('admin.sponsors.form.description_placeholder')}
            rows={3}
            className="w-full bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-lg px-3 py-2.5 text-sm text-white placeholder:text-zinc-600 focus:border-yellow-500/50 focus:outline-none resize-y"
          />
        </div>

        <label className="flex items-center gap-2.5 cursor-pointer select-none">
          <input
            type="checkbox"
            checked={form.isActive}
            onChange={(e) => update('isActive', e.target.checked)}
            className="h-4 w-4 rounded border-zinc-700 bg-zinc-900 text-yellow-500 focus:ring-yellow-500/50"
          />
          <span className="text-sm text-zinc-300">{t('admin.sponsors.form.is_active')}</span>
        </label>

        <div className="flex flex-col-reverse lg:flex-row lg:justify-end gap-2 pt-2">
          <button
            type="button"
            onClick={onClose}
            disabled={saving}
            className="px-4 py-2.5 text-sm font-bold text-zinc-300 bg-zinc-800/50 border border-zinc-800 rounded-lg hover:bg-zinc-800 transition-colors disabled:opacity-50"
          >
            {t('admin.sponsors.form.cancel')}
          </button>
          <button
            type="submit"
            disabled={saving}
            className="px-4 py-2.5 text-sm font-black uppercase tracking-wider text-black bg-yellow-500 rounded-lg hover:bg-yellow-400 transition-colors disabled:opacity-50 flex items-center justify-center gap-2"
          >
            {saving && <LoadingSpinner size="xs" />}
            {saving ? t('admin.sponsors.form.saving') : t('admin.sponsors.form.save')}
          </button>
        </div>
      </form>
    </Modal>
  );
}
