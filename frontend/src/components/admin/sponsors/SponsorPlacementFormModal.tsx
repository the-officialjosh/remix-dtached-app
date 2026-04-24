import { useEffect, useState } from 'react';
import { Modal } from '../../shared/Modal';
import { LoadingSpinner } from '../../shared/LoadingSpinner';
import { ErrorBanner } from '../../shared/ErrorBanner';
import { useLanguage } from '../../../lib/LanguageContext';
import { api } from '../../../lib/api';
import type { Sponsor } from '../../../types/sponsor';
import type {
  SponsorPlacement,
  SponsorPlacementCreateInput,
  SponsorPlacementUpdateInput,
  SponsorSlot,
} from '../../../types/sponsorPlacement';
import { SPONSOR_SLOTS } from '../../../types/sponsorPlacement';

interface SponsorPlacementFormModalProps {
  open: boolean;
  eventId: number | null;
  placement: SponsorPlacement | null;
  sponsors: Sponsor[];
  onClose: () => void;
  onSaved: () => void;
}

interface FormState {
  sponsorId: string; // stored as string because <select> values are strings
  slot: SponsorSlot | '';
  activeFrom: string;
  activeTo: string;
}

const EMPTY_FORM: FormState = {
  sponsorId: '',
  slot: '',
  activeFrom: '',
  activeTo: '',
};

// Trim a datetime-local string to null if blank. When the <input> is left
// empty we want the DTO field to be null, not an empty string.
const toIsoOrNull = (value: string): string | null =>
  value.trim() ? value : null;

export default function SponsorPlacementFormModal({
  open, eventId, placement, sponsors, onClose, onSaved,
}: SponsorPlacementFormModalProps) {
  const { t } = useLanguage();
  const [form, setForm] = useState<FormState>(EMPTY_FORM);
  const [fieldErrors, setFieldErrors] = useState<Partial<Record<keyof FormState, string>>>({});
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!open) return;
    if (placement) {
      setForm({
        sponsorId: String(placement.sponsorId),
        slot: placement.slot,
        activeFrom: placement.activeFrom ? placement.activeFrom.slice(0, 16) : '',
        activeTo: placement.activeTo ? placement.activeTo.slice(0, 16) : '',
      });
    } else {
      setForm(EMPTY_FORM);
    }
    setFieldErrors({});
    setSubmitError(null);
    setSaving(false);
  }, [open, placement]);

  const update = <K extends keyof FormState>(key: K, value: FormState[K]) => {
    setForm((prev) => ({ ...prev, [key]: value }));
  };

  const validate = (): boolean => {
    const next: Partial<Record<keyof FormState, string>> = {};
    if (!form.sponsorId) next.sponsorId = t('admin.placements.form.errors.sponsor_required');
    if (!form.slot) next.slot = t('admin.placements.form.errors.slot_required');
    if (!eventId) next.sponsorId = t('admin.placements.form.errors.event_required');
    if (form.activeFrom && form.activeTo && form.activeFrom >= form.activeTo) {
      next.activeTo = t('admin.placements.form.errors.date_order');
    }
    setFieldErrors(next);
    return Object.keys(next).length === 0;
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!validate() || saving || !eventId) return;

    setSaving(true);
    setSubmitError(null);
    try {
      if (placement) {
        const body: SponsorPlacementUpdateInput = {
          sponsorId: Number(form.sponsorId),
          slot: form.slot as SponsorSlot,
          activeFrom: toIsoOrNull(form.activeFrom),
          activeTo: toIsoOrNull(form.activeTo),
        };
        await api.admin.updateSponsorPlacement(placement.id, body);
      } else {
        const body: SponsorPlacementCreateInput = {
          eventId,
          sponsorId: Number(form.sponsorId),
          slot: form.slot as SponsorSlot,
          activeFrom: toIsoOrNull(form.activeFrom),
          activeTo: toIsoOrNull(form.activeTo),
        };
        await api.admin.createSponsorPlacement(body);
      }
      onSaved();
    } catch (err) {
      const message = err instanceof Error ? err.message : t('admin.placements.save_error');
      setSubmitError(message);
      setSaving(false);
    }
  };

  const title = placement ? t('admin.placements.edit') : t('admin.placements.assign');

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
          <label htmlFor="placement-sponsor" className="block text-[10px] font-bold uppercase tracking-widest text-zinc-500">
            {t('admin.placements.form.sponsor')}
          </label>
          <select
            id="placement-sponsor"
            value={form.sponsorId}
            onChange={(e) => update('sponsorId', e.target.value)}
            className="w-full bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-lg px-3 py-2.5 text-sm text-white focus:border-yellow-500/50 focus:outline-none"
            required
          >
            <option value="">{t('admin.placements.form.sponsor_placeholder')}</option>
            {sponsors.map((s) => (
              <option key={s.id} value={s.id}>{s.name}</option>
            ))}
          </select>
          {fieldErrors.sponsorId && <p className="text-xs text-red-400">{fieldErrors.sponsorId}</p>}
        </div>

        <div className="space-y-1.5">
          <label htmlFor="placement-slot" className="block text-[10px] font-bold uppercase tracking-widest text-zinc-500">
            {t('admin.placements.form.slot')}
          </label>
          <select
            id="placement-slot"
            value={form.slot}
            onChange={(e) => update('slot', e.target.value as SponsorSlot | '')}
            className="w-full bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-lg px-3 py-2.5 text-sm text-white focus:border-yellow-500/50 focus:outline-none"
            required
          >
            <option value="">{t('admin.placements.form.slot_placeholder')}</option>
            {SPONSOR_SLOTS.map((slot) => (
              <option key={slot} value={slot}>{t(`admin.placements.slot.${slot}`)}</option>
            ))}
          </select>
          {fieldErrors.slot && <p className="text-xs text-red-400">{fieldErrors.slot}</p>}
        </div>

        <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
          <div className="space-y-1.5">
            <label htmlFor="placement-active-from" className="block text-[10px] font-bold uppercase tracking-widest text-zinc-500">
              {t('admin.placements.form.active_from')}
            </label>
            <input
              id="placement-active-from"
              type="datetime-local"
              value={form.activeFrom}
              onChange={(e) => update('activeFrom', e.target.value)}
              className="w-full bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-lg px-3 py-2.5 text-sm text-white focus:border-yellow-500/50 focus:outline-none"
            />
          </div>
          <div className="space-y-1.5">
            <label htmlFor="placement-active-to" className="block text-[10px] font-bold uppercase tracking-widest text-zinc-500">
              {t('admin.placements.form.active_to')}
            </label>
            <input
              id="placement-active-to"
              type="datetime-local"
              value={form.activeTo}
              onChange={(e) => update('activeTo', e.target.value)}
              className="w-full bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-lg px-3 py-2.5 text-sm text-white focus:border-yellow-500/50 focus:outline-none"
            />
            {fieldErrors.activeTo && <p className="text-xs text-red-400">{fieldErrors.activeTo}</p>}
          </div>
        </div>

        <div className="flex flex-col-reverse lg:flex-row lg:justify-end gap-2 pt-2">
          <button
            type="button"
            onClick={onClose}
            disabled={saving}
            className="px-4 py-2.5 text-sm font-bold text-zinc-300 bg-zinc-800/50 border border-zinc-800 rounded-lg hover:bg-zinc-800 transition-colors disabled:opacity-50"
          >
            {t('admin.placements.form.cancel')}
          </button>
          <button
            type="submit"
            disabled={saving}
            className="px-4 py-2.5 text-sm font-black uppercase tracking-wider text-black bg-yellow-500 rounded-lg hover:bg-yellow-400 transition-colors disabled:opacity-50 flex items-center justify-center gap-2"
          >
            {saving && <LoadingSpinner size="xs" />}
            {saving ? t('admin.placements.form.saving') : t('admin.placements.form.save')}
          </button>
        </div>
      </form>
    </Modal>
  );
}
