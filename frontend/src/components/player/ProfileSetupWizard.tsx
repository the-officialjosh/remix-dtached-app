import React, { useState, useRef } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { User, Shield, MapPin, Camera, Video, ChevronRight, ChevronLeft, AlertTriangle, Upload } from 'lucide-react';
import type { LucideIcon } from 'lucide-react';
import { cn } from '../../lib/utils';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import { uploadImage } from '../../lib/api';
import { api } from '../../lib/api';

// ═══════════════════════════════════════════════════════════════════════════════
// PROFILE SETUP WIZARD — 5-step onboarding for new players
// All fields required (except videoUrl). Beautiful, mobile-first, step-by-step.
// ═══════════════════════════════════════════════════════════════════════════════

interface ProfileSetupWizardProps {
  onComplete: () => void;
}

type Step = 1 | 2 | 3 | 4 | 5;

const POSITIONS = ['QB', 'WR', 'RB', 'TE', 'DB', 'LB', 'DL', 'OL', 'K', 'P', 'ATH'];
const TOTAL_STEPS = 5;

// ── Step definitions ──────────────────────────────────────────────────────────

interface StepDef {
  number: Step;
  titleKey: string;
  subtitleKey: string;
  icon: LucideIcon;
}

const STEPS: StepDef[] = [
  { number: 1, titleKey: 'wizard.step1_title', subtitleKey: 'wizard.step1_subtitle', icon: User },
  { number: 2, titleKey: 'wizard.step2_title', subtitleKey: 'wizard.step2_subtitle', icon: Shield },
  { number: 3, titleKey: 'wizard.step3_title', subtitleKey: 'wizard.step3_subtitle', icon: MapPin },
  { number: 4, titleKey: 'wizard.step4_title', subtitleKey: 'wizard.step4_subtitle', icon: Camera },
  { number: 5, titleKey: 'wizard.step5_title', subtitleKey: 'wizard.step5_subtitle', icon: Video },
];

// ── Height / Weight options ───────────────────────────────────────────────────
const HEIGHTS = Array.from({ length: 37 }, (_, i) => {
  const feet = Math.floor((i + 48) / 12);
  const inches = (i + 48) % 12;
  return `${feet}'${inches}"`;
});

const WEIGHTS = Array.from({ length: 55 }, (_, i) => `${80 + i * 5} lbs`);

// ── Glass utility ─────────────────────────────────────────────────────────────
const glass = 'bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl';
const inputClass = 'w-full bg-zinc-900 border border-zinc-800 p-3.5 rounded-xl text-white text-sm placeholder:text-zinc-600 focus:border-yellow-500/50 focus:outline-none transition-colors';

// ═══════════════════════════════════════════════════════════════════════════════

export default function ProfileSetupWizard({ onComplete }: ProfileSetupWizardProps) {
  const { user, token } = useAuth();
  const { t } = useLanguage();

  const [step, setStep] = useState<Step>(1);
  const [direction, setDirection] = useState<1 | -1>(1);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [uploading, setUploading] = useState<'profile' | 'card' | null>(null);
  const profilePhotoRef = useRef<HTMLInputElement>(null);
  const cardPhotoRef = useRef<HTMLInputElement>(null);

  // ── Form state (pre-fill from auth) ─────────────────────────────────────
  const [form, setForm] = useState({
    firstName: user?.firstName || '',
    lastName: user?.lastName || '',
    dob: '',
    gender: '',
    position: '',
    height: '',
    weight: '',
    preferredDivision: '',
    jerseyNumber: '',
    city: '',
    province: '',
    photoUrl: user?.photoUrl || '',
    cardPhotoUrl: '',
    bio: '',
    videoUrl: '',
  });

  const set = (field: string, value: string) => setForm(f => ({ ...f, [field]: value }));

  // ── Minor-safety notice (#766) ──────────────────────────────────────────
  // Compute age from the ISO 'YYYY-MM-DD' value emitted by <input type="date">.
  // Returns null when DOB is missing or unparseable; otherwise an integer.
  const computeAge = (iso: string): number | null => {
    if (!iso) return null;
    const birth = new Date(iso);
    if (Number.isNaN(birth.getTime())) return null;
    const today = new Date();
    let age = today.getFullYear() - birth.getFullYear();
    const m = today.getMonth() - birth.getMonth();
    if (m < 0 || (m === 0 && today.getDate() < birth.getDate())) age--;
    return age;
  };
  const playerAge = computeAge(form.dob);
  const isMinor = playerAge !== null && playerAge < 18;

  // ── Validation per step ─────────────────────────────────────────────────
  const isStepValid = (s: Step): boolean => {
    switch (s) {
      case 1: return !!(form.firstName && form.lastName && form.dob && form.gender);
      case 2: return !!(form.position && form.height && form.weight && form.jerseyNumber);
      case 3: return !!(form.city && form.province);
      case 4: return !!form.photoUrl;
      case 5: return !!form.bio; // videoUrl is optional
      default: return false;
    }
  };

  // ── Navigation ──────────────────────────────────────────────────────────
  const goNext = () => {
    if (step < TOTAL_STEPS && isStepValid(step)) {
      setDirection(1);
      setStep((step + 1) as Step);
    }
  };

  const goBack = () => {
    if (step > 1) {
      setDirection(-1);
      setStep((step - 1) as Step);
    }
  };

  // ── Photo upload handlers ───────────────────────────────────────────────
  const uploadFor = async (
    e: React.ChangeEvent<HTMLInputElement>,
    slot: 'profile' | 'card',
    field: 'photoUrl' | 'cardPhotoUrl',
  ) => {
    const file = e.target.files?.[0];
    if (!file || !token) return;
    setUploading(slot);
    try {
      const url = await uploadImage(file);
      set(field, url);
    } catch (err) {
      console.warn('Upload failed:', err);
      setError(t('wizard.upload_failed') || 'Photo upload failed. Please try again.');
    } finally {
      setUploading(null);
    }
  };
  const handlePhotoUpload = (e: React.ChangeEvent<HTMLInputElement>) => uploadFor(e, 'profile', 'photoUrl');
  const handleCardPhotoUpload = (e: React.ChangeEvent<HTMLInputElement>) => uploadFor(e, 'card', 'cardPhotoUrl');

  // ── Submit ──────────────────────────────────────────────────────────────
  const handleSubmit = async () => {
    if (!isStepValid(5) || !token) return;
    setSaving(true);
    setError('');
    try {
      const body = {
        firstName: form.firstName,
        lastName: form.lastName,
        dob: form.dob,
        gender: form.gender,
        position: form.position,
        preferredDivision: form.preferredDivision || undefined,
        height: form.height,
        weight: form.weight,
        jerseyNumber: parseInt(form.jerseyNumber) || undefined,
        city: form.city,
        province: form.province,
        photoUrl: form.photoUrl || undefined,
        cardPhotoUrl: form.cardPhotoUrl || undefined,
        bio: form.bio,
        videoUrl: form.videoUrl || undefined,
      };
      await api.players.register(body);
      onComplete();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Something went wrong');
    } finally {
      setSaving(false);
    }
  };

  // ── Current step def ────────────────────────────────────────────────────
  const currentStep = STEPS[step - 1];
  const valid = isStepValid(step);

  // ── Slide animation variants ────────────────────────────────────────────
  const slideVariants = {
    enter: (dir: number) => ({ x: dir > 0 ? 80 : -80, opacity: 0 }),
    center: { x: 0, opacity: 1 },
    exit: (dir: number) => ({ x: dir > 0 ? -80 : 80, opacity: 0 }),
  };

  return (
    <div className="max-w-lg mx-auto px-4 py-6 sm:py-10">
      {/* ─── Header ──────────────────────────────────────────────────────── */}
      <div className="text-center mb-8">
        <div className="w-14 h-14 bg-yellow-500/10 border border-yellow-500/20 rounded-2xl flex items-center justify-center mx-auto mb-4">
          <currentStep.icon className="w-7 h-7 text-yellow-500" />
        </div>
        <h1 className="text-2xl font-black text-white italic uppercase tracking-tighter">
          {t('wizard.title')}
        </h1>
        <p className="text-sm text-zinc-500 mt-1.5">
          {t('wizard.subtitle')}
        </p>
      </div>

      {/* ─── Progress Bar ────────────────────────────────────────────────── */}
      <div
        className="flex items-center gap-1.5 mb-8"
        role="progressbar"
        aria-valuenow={step}
        aria-valuemin={0}
        aria-valuemax={TOTAL_STEPS}
        aria-label={t('wizard.progress_label')}
      >
        {STEPS.map((s) => (
          <div key={s.number} className="flex-1 h-1.5 rounded-full overflow-hidden bg-zinc-800">
            <motion.div
              className={cn(
                'h-full rounded-full',
                s.number < step ? 'bg-emerald-500' : s.number === step ? 'bg-yellow-500' : 'bg-zinc-800'
              )}
              initial={{ width: '0%' }}
              animate={{ width: s.number <= step ? '100%' : '0%' }}
              transition={{ duration: 0.4, ease: 'easeOut' }}
            />
          </div>
        ))}
      </div>

      {/* Step label */}
      <div className="flex items-center justify-between mb-4">
        <p className="text-[10px] text-zinc-600 font-bold uppercase tracking-widest">
          {t('wizard.step_of').replace('{current}', String(step)).replace('{total}', String(TOTAL_STEPS))}
        </p>
        <p className="text-xs font-black text-white uppercase italic tracking-tighter">
          {t(currentStep.titleKey)}
        </p>
      </div>

      {/* ─── Step Content ────────────────────────────────────────────────── */}
      <div className={cn(glass, 'p-6 overflow-hidden')}>
        <AnimatePresence mode="wait" custom={direction}>
          <motion.div
            key={step}
            custom={direction}
            variants={slideVariants}
            initial="enter"
            animate="center"
            exit="exit"
            transition={{ duration: 0.3, ease: [0.25, 0.46, 0.45, 0.94] }}
            className="space-y-4"
          >
            {/* STEP 1: Personal Info */}
            {step === 1 && (
              <>
                <p className="text-xs text-zinc-500 mb-2">{t(currentStep.subtitleKey)}</p>
                <div className="grid grid-cols-2 gap-3">
                  <div>
                    <label htmlFor="wizard-first-name" className="sr-only">{t('wizard.first_name')}</label>
                    <input
                      id="wizard-first-name"
                      placeholder={t('wizard.first_name')}
                      className={inputClass}
                      value={form.firstName}
                      onChange={e => set('firstName', e.target.value)}
                    />
                  </div>
                  <div>
                    <label htmlFor="wizard-last-name" className="sr-only">{t('wizard.last_name')}</label>
                    <input
                      id="wizard-last-name"
                      placeholder={t('wizard.last_name')}
                      className={inputClass}
                      value={form.lastName}
                      onChange={e => set('lastName', e.target.value)}
                    />
                  </div>
                </div>
                <div>
                  <label htmlFor="wizard-dob" className="sr-only">{t('wizard.dob')}</label>
                  <input
                    id="wizard-dob"
                    type={form.dob ? 'date' : 'text'}
                    placeholder={t('wizard.dob')}
                    onFocus={e => { e.target.type = 'date'; }}
                    onBlur={e => { if (!e.target.value) e.target.type = 'text'; }}
                    className={cn(inputClass, form.dob ? 'text-white' : 'text-zinc-600')}
                    value={form.dob}
                    onChange={e => set('dob', e.target.value)}
                  />
                </div>
                {isMinor && playerAge !== null && (
                  <div
                    role="note"
                    className="flex gap-2 items-start bg-yellow-500/10 border border-yellow-500/30 rounded-xl p-3 text-xs text-yellow-200/90"
                  >
                    <Shield className="w-4 h-4 mt-0.5 shrink-0 text-yellow-400" />
                    <span>{t('wizard.minor_privacy_notice').replace('{age}', String(playerAge))}</span>
                  </div>
                )}
                <fieldset>
                  <legend className="text-[10px] text-zinc-500 font-bold uppercase tracking-widest mb-2">{t('wizard.gender')}</legend>
                  <div className="grid grid-cols-2 gap-3">
                    {['Male', 'Female'].map(g => (
                      <button
                        key={g}
                        type="button"
                        onClick={() => set('gender', g)}
                        className={cn(
                          'py-3 rounded-xl text-sm font-bold transition-all border',
                          form.gender === g
                            ? 'bg-yellow-500/15 border-yellow-500/30 text-yellow-500'
                            : 'bg-zinc-900 border-zinc-800 text-zinc-500 hover:border-zinc-600'
                        )}
                      >
                        {g === 'Male' ? t('form.male') || 'Boy' : t('form.female') || 'Girl'}
                      </button>
                    ))}
                  </div>
                </fieldset>
              </>
            )}

            {/* STEP 2: Player Details */}
            {step === 2 && (
              <>
                <p className="text-xs text-zinc-500 mb-2">{t(currentStep.subtitleKey)}</p>
                <div>
                  <p className="text-[10px] text-zinc-500 font-bold uppercase tracking-widest mb-2">{t('wizard.position')}</p>
                  <div className="flex flex-wrap gap-2">
                    {POSITIONS.map(p => (
                      <button
                        key={p}
                        type="button"
                        onClick={() => set('position', p)}
                        className={cn(
                          'px-3.5 py-2 rounded-lg text-xs font-black uppercase tracking-wider border transition-all',
                          form.position === p
                            ? 'bg-yellow-500/15 border-yellow-500/30 text-yellow-500 shadow-[0_0_12px_rgba(234,179,8,0.08)]'
                            : 'bg-zinc-900 border-zinc-800 text-zinc-500 hover:border-zinc-600'
                        )}
                      >
                        {p}
                      </button>
                    ))}
                  </div>
                </div>
                <div>
                  <p className="text-[10px] text-zinc-500 font-bold uppercase tracking-widest mb-2">{t('player.profile.division')}</p>
                  <div className="flex flex-wrap gap-1.5">
                    {(['U14', 'U16', 'U18', 'ELITE'] as const).map((value) => (
                      <button
                        key={value}
                        type="button"
                        onClick={() => set('preferredDivision', value)}
                        className={cn(
                          'px-3 py-2 rounded-xl text-[10px] font-bold uppercase tracking-wider border transition-all',
                          form.preferredDivision === value
                            ? 'bg-yellow-500/10 border-yellow-500/50 text-yellow-500'
                            : 'bg-zinc-900 border-zinc-800 text-zinc-400 hover:border-zinc-600'
                        )}
                      >
                        {value === 'ELITE' ? 'ELITE' : value.replace('U', '') + 'U'}
                      </button>
                    ))}
                  </div>
                </div>
                <div className="grid grid-cols-2 gap-3">
                  <div>
                    <label htmlFor="wizard-height" className="block text-[10px] text-zinc-500 font-bold uppercase tracking-widest mb-1.5">{t('wizard.height')}</label>
                    <select
                      id="wizard-height"
                      className={cn(inputClass, form.height ? 'text-white' : 'text-zinc-600')}
                      value={form.height}
                      onChange={e => set('height', e.target.value)}
                    >
                      <option value="" disabled>{t('wizard.height')}</option>
                      {HEIGHTS.map(h => <option key={h} value={h}>{h}</option>)}
                    </select>
                  </div>
                  <div>
                    <label htmlFor="wizard-weight" className="block text-[10px] text-zinc-500 font-bold uppercase tracking-widest mb-1.5">{t('wizard.weight')}</label>
                    <select
                      id="wizard-weight"
                      className={cn(inputClass, form.weight ? 'text-white' : 'text-zinc-600')}
                      value={form.weight}
                      onChange={e => set('weight', e.target.value)}
                    >
                      <option value="" disabled>{t('wizard.weight')}</option>
                      {WEIGHTS.map(w => <option key={w} value={w}>{w}</option>)}
                    </select>
                  </div>
                </div>
                <div>
                  <label htmlFor="wizard-jersey" className="block text-[10px] text-zinc-500 font-bold uppercase tracking-widest mb-1.5">{t('wizard.jersey')}</label>
                  <input
                    id="wizard-jersey"
                    type="number"
                    placeholder="#"
                    min={0}
                    max={99}
                    className={inputClass}
                    value={form.jerseyNumber}
                    onChange={e => set('jerseyNumber', e.target.value)}
                  />
                </div>
              </>
            )}

            {/* STEP 3: Location */}
            {step === 3 && (
              <>
                <p className="text-xs text-zinc-500 mb-2">{t(currentStep.subtitleKey)}</p>
                <div>
                  <label htmlFor="wizard-city" className="block text-[10px] text-zinc-500 font-bold uppercase tracking-widest mb-1.5">{t('wizard.city')}</label>
                  <input
                    id="wizard-city"
                    placeholder={t('wizard.city')}
                    className={inputClass}
                    value={form.city}
                    onChange={e => set('city', e.target.value)}
                  />
                </div>
                <div>
                  <label htmlFor="wizard-province" className="block text-[10px] text-zinc-500 font-bold uppercase tracking-widest mb-1.5">{t('wizard.province')}</label>
                  <input
                    id="wizard-province"
                    placeholder={t('wizard.province')}
                    className={inputClass}
                    value={form.province}
                    onChange={e => set('province', e.target.value)}
                  />
                </div>
              </>
            )}

            {/* STEP 4: Photo — profile (1:1) + optional card (action-shot) */}
            {step === 4 && (
              <>
                <p className="text-xs text-zinc-500 mb-2">{t(currentStep.subtitleKey)}</p>

                {/* Profile Photo — 1:1 headshot, required */}
                <div>
                  <p className="text-[10px] text-zinc-500 font-bold uppercase tracking-widest mb-2">{t('wizard.profile_photo')}</p>
                  <button
                    type="button"
                    onClick={() => profilePhotoRef.current?.click()}
                    disabled={uploading === 'profile'}
                    className={cn(
                      'w-full aspect-square max-w-[160px] mx-auto rounded-2xl border-2 border-dashed transition-all flex flex-col items-center justify-center gap-2 overflow-hidden',
                      form.photoUrl
                        ? 'border-emerald-500/30'
                        : 'border-zinc-700 hover:border-yellow-500/30'
                    )}
                  >
                    {form.photoUrl ? (
                      <img src={form.photoUrl} alt="Profile" className="w-full h-full object-cover" referrerPolicy="no-referrer" />
                    ) : uploading === 'profile' ? (
                      <div className="w-6 h-6 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
                    ) : (
                      <>
                        <Upload className="w-6 h-6 text-zinc-600" />
                        <span className="text-[10px] text-zinc-600 font-bold">{t('wizard.upload_photo')}</span>
                      </>
                    )}
                  </button>
                  <input ref={profilePhotoRef} type="file" accept="image/*" className="hidden" onChange={handlePhotoUpload} />
                  <p className="text-center text-[10px] text-zinc-600 mt-2">{t('wizard.profile_photo_hint')}</p>
                </div>

                {/* Card Photo — action-shot, optional (issue #933) */}
                <div className="pt-2">
                  <p className="text-[10px] text-zinc-500 font-bold uppercase tracking-widest mb-2">
                    {t('wizard.card_photo')} <span className="text-zinc-700">({t('wizard.optional')})</span>
                  </p>
                  <button
                    type="button"
                    onClick={() => cardPhotoRef.current?.click()}
                    disabled={uploading === 'card'}
                    style={{ aspectRatio: '2.5 / 3.5' }}
                    className={cn(
                      'w-full max-w-[140px] mx-auto rounded-2xl border-2 border-dashed transition-all flex flex-col items-center justify-center gap-2 overflow-hidden',
                      form.cardPhotoUrl
                        ? 'border-emerald-500/30'
                        : 'border-zinc-700 hover:border-yellow-500/30'
                    )}
                  >
                    {form.cardPhotoUrl ? (
                      <img src={form.cardPhotoUrl} alt="Action shot" className="w-full h-full object-cover" referrerPolicy="no-referrer" />
                    ) : uploading === 'card' ? (
                      <div className="w-6 h-6 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
                    ) : (
                      <>
                        <Upload className="w-6 h-6 text-zinc-600" />
                        <span className="text-[10px] text-zinc-600 font-bold text-center px-2">{t('wizard.upload_card_photo')}</span>
                      </>
                    )}
                  </button>
                  <input ref={cardPhotoRef} type="file" accept="image/*" className="hidden" onChange={handleCardPhotoUpload} />
                  <p className="text-center text-[10px] text-zinc-600 mt-2">{t('wizard.card_photo_hint')}</p>
                </div>
              </>
            )}

            {/* STEP 5: Bio & Video */}
            {step === 5 && (
              <>
                <p className="text-xs text-zinc-500 mb-2">{t(currentStep.subtitleKey)}</p>
                <div>
                  <label htmlFor="wizard-bio" className="block text-[10px] text-zinc-500 font-bold uppercase tracking-widest mb-1.5">
                    {t('wizard.bio')} <span className="text-yellow-500/60">*</span>
                  </label>
                  <textarea
                    id="wizard-bio"
                    placeholder={t('wizard.bio_placeholder')}
                    rows={4}
                    className={cn(inputClass, 'resize-none')}
                    value={form.bio}
                    onChange={e => set('bio', e.target.value)}
                  />
                </div>
                <div>
                  <label htmlFor="wizard-video" className="block text-[10px] text-zinc-500 font-bold uppercase tracking-widest mb-1.5">
                    {t('wizard.video_url')} <span className="text-zinc-700">({t('wizard.optional')})</span>
                  </label>
                  <input
                    id="wizard-video"
                    placeholder={t('wizard.video_placeholder')}
                    className={inputClass}
                    value={form.videoUrl}
                    onChange={e => set('videoUrl', e.target.value)}
                  />
                </div>
              </>
            )}
          </motion.div>
        </AnimatePresence>
      </div>

      {/* ─── Error ───────────────────────────────────────────────────────── */}
      {error && (
        <motion.div
          role="alert"
          aria-live="polite"
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          className="flex items-center gap-2 mt-4 p-3 bg-red-500/10 border border-red-500/20 rounded-xl text-sm text-red-400"
        >
          <AlertTriangle className="w-4 h-4 shrink-0" />
          {error}
        </motion.div>
      )}

      {/* ─── Navigation Buttons ──────────────────────────────────────────── */}
      <div className="flex gap-3 mt-6">
        {step > 1 && (
          <button
            type="button"
            onClick={goBack}
            className="flex items-center gap-1.5 px-5 py-3.5 bg-zinc-800 text-zinc-400 font-bold text-xs uppercase tracking-widest rounded-xl hover:bg-zinc-700 hover:text-white transition-all"
          >
            <ChevronLeft className="w-4 h-4" />
            {t('wizard.back')}
          </button>
        )}

        {step < TOTAL_STEPS ? (
          <button
            type="button"
            onClick={goNext}
            disabled={!valid}
            className={cn(
              'flex-1 flex items-center justify-center gap-2 py-3.5 font-black text-sm uppercase tracking-widest rounded-xl transition-all',
              valid
                ? 'bg-yellow-500 text-black hover:bg-yellow-400 shadow-[0_0_20px_rgba(234,179,8,0.15)]'
                : 'bg-zinc-800 text-zinc-600 cursor-not-allowed'
            )}
          >
            {t('wizard.continue')}
            <ChevronRight className="w-4 h-4" />
          </button>
        ) : (
          <button
            type="button"
            onClick={handleSubmit}
            disabled={!valid || saving}
            className={cn(
              'flex-1 py-3.5 font-black text-sm uppercase tracking-widest rounded-xl transition-all',
              valid && !saving
                ? 'bg-yellow-500 text-black hover:bg-yellow-400 shadow-[0_0_20px_rgba(234,179,8,0.15)]'
                : 'bg-zinc-800 text-zinc-600 cursor-not-allowed'
            )}
          >
            {saving ? t('wizard.creating') : t('wizard.complete')}
          </button>
        )}
      </div>
    </div>
  );
}
