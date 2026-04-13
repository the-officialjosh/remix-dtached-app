import React, { useState } from 'react';
import { motion } from 'motion/react';
import type { TournamentEvent } from '../../types';
import {
  Send, Users, Mail, Phone, MapPin, Globe, Trophy, ChevronDown,
  Plus, Minus, CheckCircle, MessageSquare, Flame, ArrowRight, Loader2
} from 'lucide-react';
import { cn } from '../../lib/utils';
import { useLanguage } from '../../lib/LanguageContext';
import { API_URL as API } from '../../lib/api';

interface ContactPageProps {
  publishedEvents: TournamentEvent[];
}

/* ─── Pretty select wrapper ─── */
function FormSelect({ label, required, value, onChange, children, id }: {
  label: string; required?: boolean; value: string; onChange: (v: string) => void; children: React.ReactNode; id: string;
}) {
  return (
    <div>
      <label htmlFor={id} className="block text-[10px] font-black text-zinc-400 uppercase tracking-widest mb-2">
        {label} {required && <span className="text-red-400">*</span>}
      </label>
      <div className="relative">
        <select
          id={id}
          value={value}
          onChange={e => onChange(e.target.value)}
          required={required}
          className="w-full bg-zinc-800/50 border border-zinc-700 rounded-xl px-4 py-3 text-sm text-white appearance-none focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all outline-none"
        >
          {children}
        </select>
        <ChevronDown className="absolute right-3 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500 pointer-events-none" />
      </div>
    </div>
  );
}

function FormInput({ label, required, type = 'text', placeholder, value, onChange, id }: {
  label: string; required?: boolean; type?: string; placeholder?: string; value: string; onChange: (v: string) => void; id: string;
}) {
  return (
    <div>
      <label htmlFor={id} className="block text-[10px] font-black text-zinc-400 uppercase tracking-widest mb-2">
        {label} {required && <span className="text-red-400">*</span>}
      </label>
      <input
        id={id}
        type={type}
        placeholder={placeholder}
        value={value}
        onChange={e => onChange(e.target.value)}
        required={required}
        className="w-full bg-zinc-800/50 border border-zinc-700 rounded-xl px-4 py-3 text-sm text-white placeholder:text-zinc-600 focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all outline-none"
      />
    </div>
  );
}

function FormTextarea({ label, required, placeholder, value, onChange, id, rows = 4 }: {
  label: string; required?: boolean; placeholder?: string; value: string; onChange: (v: string) => void; id: string; rows?: number;
}) {
  return (
    <div>
      <label htmlFor={id} className="block text-[10px] font-black text-zinc-400 uppercase tracking-widest mb-2">
        {label} {required && <span className="text-red-400">*</span>}
      </label>
      <textarea
        id={id}
        rows={rows}
        placeholder={placeholder}
        value={value}
        onChange={e => onChange(e.target.value)}
        required={required}
        className="w-full bg-zinc-800/50 border border-zinc-700 rounded-xl px-4 py-3 text-sm text-white placeholder:text-zinc-600 focus:border-yellow-500/50 focus:ring-1 focus:ring-yellow-500/20 transition-all outline-none resize-none"
      />
    </div>
  );
}

/* ─── Achievement Row ─── */
interface AchievementRowProps {
  index: number;
  achievement: { event: string; place: string };
  onChange: (a: { event: string; place: string }) => void;
  t: (key: string) => string;
}

const AchievementRow: React.FC<AchievementRowProps> = ({ index, achievement, onChange, t }) => {
  return (
    <div className="flex gap-3 items-end">
      <div className="flex-1">
        <label className="block text-[9px] font-bold text-zinc-500 uppercase tracking-widest mb-1">
          {t('contact.achievement_event')} #{index + 1}
        </label>
        <input
          type="text"
          placeholder={t('contact.achievement_event_ph')}
          value={achievement.event}
          onChange={e => onChange({ ...achievement, event: e.target.value })}
          className="w-full bg-zinc-800/50 border border-zinc-700 rounded-xl px-4 py-2.5 text-sm text-white placeholder:text-zinc-600 focus:border-yellow-500/50 transition-all outline-none"
        />
      </div>
      <div className="w-40">
        <label className="block text-[9px] font-bold text-zinc-500 uppercase tracking-widest mb-1">
          {t('contact.achievement_place')}
        </label>
        <div className="relative">
          <select
            value={achievement.place}
            onChange={e => onChange({ ...achievement, place: e.target.value })}
            className="w-full bg-zinc-800/50 border border-zinc-700 rounded-xl px-3 py-2.5 text-sm text-white appearance-none focus:border-yellow-500/50 transition-all outline-none"
          >
            <option value="">{t('contact.select')}</option>
            <option value="Champion">Champion</option>
            <option value="Runner Up">{t('contact.runner_up')}</option>
            <option value="3rd Place">{t('contact.third_place')}</option>
            <option value="4th Place">{t('contact.fourth_place')}</option>
          </select>
          <ChevronDown className="absolute right-2 top-1/2 -translate-y-1/2 w-3.5 h-3.5 text-zinc-500 pointer-events-none" />
        </div>
      </div>
    </div>
  );
};

export default function ContactPage({ publishedEvents }: ContactPageProps) {
  const { t } = useLanguage();

  // ─── Team Interest Form ───
  const [teamForm, setTeamForm] = useState({
    programName: '', teamName: '', division: '', location: '',
    coachName: '', coachEmail: '', coachPhone: '', website: '',
    eventInterest: '', strengths: '', gameFilm: '',
  });
  const [achievements, setAchievements] = useState<{ event: string; place: string }[]>([
    { event: '', place: '' },
  ]);
  const [teamSubmitted, setTeamSubmitted] = useState(false);
  const [teamSubmitting, setTeamSubmitting] = useState(false);
  const [teamError, setTeamError] = useState('');

  // ─── General Contact Form ───
  const [contactForm, setContactForm] = useState({
    name: '', email: '', phone: '', subject: '', message: '',
  });
  const [contactSubmitted, setContactSubmitted] = useState(false);
  const [contactSubmitting, setContactSubmitting] = useState(false);
  const [contactError, setContactError] = useState('');

  const updateTeam = (field: string, value: string) => setTeamForm(prev => ({ ...prev, [field]: value }));
  const updateContact = (field: string, value: string) => setContactForm(prev => ({ ...prev, [field]: value }));

  const addAchievement = () => {
    if (achievements.length < 5) setAchievements(prev => [...prev, { event: '', place: '' }]);
  };
  const removeAchievement = () => {
    if (achievements.length > 1) setAchievements(prev => prev.slice(0, -1));
  };

  const handleTeamSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setTeamSubmitting(true);
    setTeamError('');
    try {
      // Build notes with all the extra fields
      const achievementStr = achievements
        .filter(a => a.event)
        .map((a, i) => `${i + 1}. ${a.event}${a.place ? ` — ${a.place}` : ''}`)
        .join('\n');

      const notes = [
        `[TEAM INTEREST SUBMISSION]`,
        `Program: ${teamForm.programName}`,
        `Division: ${teamForm.division}`,
        `Event Interest: ${teamForm.eventInterest}`,
        achievementStr ? `\nAchievements:\n${achievementStr}` : '',
        teamForm.strengths ? `\nStrengths & Notable Players:\n${teamForm.strengths}` : '',
        teamForm.gameFilm ? `\nGame Film / Highlights:\n${teamForm.gameFilm}` : '',
      ].filter(Boolean).join('\n');

      const res = await fetch(`${API}/coach-applications/public`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          fullName: teamForm.coachName,
          email: teamForm.coachEmail,
          phone: teamForm.coachPhone,
          teamName: teamForm.teamName,
          leagueOrOrg: teamForm.programName,
          city: teamForm.location,
          socialOrWebsite: teamForm.website,
          notes,
        }),
      });
      if (res.ok) {
        setTeamSubmitted(true);
      } else {
        const data = await res.json().catch(() => null);
        setTeamError(data?.error || 'Failed to submit. Please try again.');
      }
    } catch {
      setTeamError('Network error. Please try again.');
    }
    setTeamSubmitting(false);
  };

  const handleContactSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setContactSubmitting(true);
    setContactError('');
    try {
      const notes = [
        `[GENERAL CONTACT]`,
        `Subject: ${contactForm.subject}`,
        `\nMessage:\n${contactForm.message}`,
      ].join('\n');

      const res = await fetch(`${API}/coach-applications/public`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          fullName: contactForm.name,
          email: contactForm.email,
          phone: contactForm.phone || '',
          teamName: `[Contact: ${contactForm.subject}]`,
          leagueOrOrg: '',
          city: '',
          socialOrWebsite: '',
          notes,
        }),
      });
      if (res.ok) {
        setContactSubmitted(true);
      } else {
        const data = await res.json().catch(() => null);
        setContactError(data?.error || 'Failed to submit. Please try again.');
      }
    } catch {
      setContactError('Network error. Please try again.');
    }
    setContactSubmitting(false);
  };

  return (
    <div>
      <div className="space-y-20">
        {/* ══════════════════════════════════════════════
            FORM 1 — Team Interest Submission
        ══════════════════════════════════════════════ */}
        <motion.section
          initial={{ opacity: 0, y: 40 }}
          whileInView={{ opacity: 1, y: 0 }}
          viewport={{ once: true }}
          className="max-w-3xl mx-auto"
        >
          <div className="mb-8">
            <div className="flex items-center gap-3 mb-3">
              <div className="w-10 h-10 rounded-xl bg-yellow-500/10 border border-yellow-500/30 flex items-center justify-center">
                <Users className="w-5 h-5 text-yellow-500" />
              </div>
              <h2 className="text-3xl md:text-4xl font-black text-white uppercase tracking-tighter italic">{t('contact.team_title')}</h2>
            </div>
            <p className="text-zinc-400 text-sm">{t('contact.team_subtitle')}</p>
          </div>

          {/* Disclaimers */}
          <div className="space-y-2 mb-8">
            <div className="flex items-start gap-3 bg-amber-500/5 border border-amber-500/20 rounded-xl p-4">
              <span className="text-amber-400 text-xs mt-0.5">⚠️</span>
              <p className="text-xs text-amber-400/80">{t('contact.disclaimer_1')}</p>
            </div>
            <div className="flex items-start gap-3 bg-amber-500/5 border border-amber-500/20 rounded-xl p-4">
              <span className="text-amber-400 text-xs mt-0.5">⚠️</span>
              <p className="text-xs text-amber-400/80">{t('contact.disclaimer_2')}</p>
            </div>
          </div>

          {teamSubmitted ? (
            <motion.div
              initial={{ opacity: 0, scale: 0.95 }}
              animate={{ opacity: 1, scale: 1 }}
              className="bg-zinc-900 border border-green-500/30 rounded-3xl p-10 text-center space-y-4"
            >
              <CheckCircle className="w-16 h-16 text-green-500 mx-auto" />
              <h3 className="text-2xl font-black text-white uppercase">{t('contact.team_success_title')}</h3>
              <p className="text-zinc-400 text-sm max-w-md mx-auto">{t('contact.team_success_desc')}</p>
            </motion.div>
          ) : (
            <form onSubmit={handleTeamSubmit} className="bg-zinc-900 border border-zinc-800 rounded-3xl p-6 md:p-8 space-y-8">
              {teamError && (
                <div className="flex items-center gap-2 px-4 py-3 bg-red-500/10 border border-red-500/20 rounded-xl text-red-400 text-sm">
                  {teamError}
                </div>
              )}
              {/* Program Info */}
              <div>
                <p className="text-[10px] font-black text-yellow-500 uppercase tracking-[0.3em] mb-4">{t('contact.program_info')}</p>
                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                  <FormInput id="prog-name" label={t('contact.program_name')} required placeholder={t('contact.program_name_ph')} value={teamForm.programName} onChange={v => updateTeam('programName', v)} />
                  <FormInput id="team-name" label={t('contact.team_name')} required placeholder={t('contact.team_name_ph')} value={teamForm.teamName} onChange={v => updateTeam('teamName', v)} />
                  <FormSelect id="division" label={t('contact.division')} required value={teamForm.division} onChange={v => updateTeam('division', v)}>
                    <option value="">{t('contact.select_division')}</option>
                    <option value="14U Boys">14U Boys (7v7)</option>
                    <option value="14U Girls">14U Girls (Flag)</option>
                    <option value="16U Boys">16U Boys (7v7)</option>
                    <option value="16U Girls">16U Girls (Flag)</option>
                    <option value="18U Boys">18U Boys (7v7)</option>
                    <option value="18U Girls">18U Girls (Flag)</option>
                    <option value="Elite Boys">Elite Boys (7v7)</option>
                    <option value="Elite Girls">Elite Girls (Flag)</option>
                  </FormSelect>
                  <FormInput id="team-location" label={t('contact.team_location')} required placeholder={t('contact.team_location_ph')} value={teamForm.location} onChange={v => updateTeam('location', v)} />
                </div>
              </div>

              {/* Coach Info */}
              <div>
                <p className="text-[10px] font-black text-yellow-500 uppercase tracking-[0.3em] mb-4">{t('contact.contact_info')}</p>
                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                  <FormInput id="coach-name" label={t('contact.coach_name')} required placeholder={t('contact.coach_name_ph')} value={teamForm.coachName} onChange={v => updateTeam('coachName', v)} />
                  <FormInput id="coach-email" label={t('contact.coach_email')} required type="email" placeholder={t('contact.coach_email_ph')} value={teamForm.coachEmail} onChange={v => updateTeam('coachEmail', v)} />
                  <FormInput id="coach-phone" label={t('contact.coach_phone')} required type="tel" placeholder={t('contact.coach_phone_ph')} value={teamForm.coachPhone} onChange={v => updateTeam('coachPhone', v)} />
                  <FormInput id="website" label={t('contact.website')} placeholder={t('contact.website_ph')} value={teamForm.website} onChange={v => updateTeam('website', v)} />
                </div>
              </div>

              {/* Achievements */}
              <div>
                <div className="flex items-center justify-between mb-4">
                  <p className="text-[10px] font-black text-yellow-500 uppercase tracking-[0.3em]">{t('contact.achievements_title')}</p>
                  <div className="flex items-center gap-2">
                    {achievements.length > 1 && (
                      <button type="button" onClick={removeAchievement} className="w-7 h-7 rounded-lg bg-zinc-800 border border-zinc-700 flex items-center justify-center hover:border-red-500/50 transition-colors">
                        <Minus className="w-3.5 h-3.5 text-zinc-400" />
                      </button>
                    )}
                    {achievements.length < 5 && (
                      <button type="button" onClick={addAchievement} className="w-7 h-7 rounded-lg bg-zinc-800 border border-zinc-700 flex items-center justify-center hover:border-yellow-500/50 transition-colors">
                        <Plus className="w-3.5 h-3.5 text-zinc-400" />
                      </button>
                    )}
                  </div>
                </div>
                <div className="space-y-3">
                  {achievements.map((a, i) => (
                    <AchievementRow key={i} index={i} achievement={a} onChange={updated => {
                      const copy = [...achievements];
                      copy[i] = updated;
                      setAchievements(copy);
                    }} t={t} />
                  ))}
                </div>
              </div>

              {/* Additional Info */}
              <div>
                <p className="text-[10px] font-black text-yellow-500 uppercase tracking-[0.3em] mb-4">{t('contact.additional_info')}</p>
                <div className="space-y-4">
                  <FormSelect id="event-interest" label={t('contact.event_interest')} required value={teamForm.eventInterest} onChange={v => updateTeam('eventInterest', v)}>
                    <option value="">{t('contact.select_event')}</option>
                    {publishedEvents.map((ev: TournamentEvent) => (
                      <option key={ev.id} value={ev.name}>{ev.name} — {ev.city || 'Montréal'}</option>
                    ))}
                  </FormSelect>
                  <FormTextarea id="strengths" label={t('contact.strengths')} placeholder={t('contact.strengths_ph')} value={teamForm.strengths} onChange={v => updateTeam('strengths', v)} />
                  <FormTextarea id="game-film" label={t('contact.game_film')} placeholder={t('contact.game_film_ph')} value={teamForm.gameFilm} onChange={v => updateTeam('gameFilm', v)} rows={3} />
                </div>
              </div>

              <button
                type="submit"
                disabled={teamSubmitting}
                className="w-full flex items-center justify-center gap-2 px-8 py-4 bg-yellow-500 text-black font-black uppercase tracking-widest text-sm rounded-2xl hover:bg-yellow-400 transition-all shadow-[0_0_60px_rgba(234,179,8,0.2)] hover:shadow-[0_0_80px_rgba(234,179,8,0.35)] hover:scale-[1.01] disabled:opacity-60 disabled:cursor-not-allowed"
              >
                {teamSubmitting ? (
                  <><Loader2 className="w-4 h-4 animate-spin" /> Submitting...</>
                ) : (
                  <>{t('contact.submit_interest')} <ArrowRight className="w-4 h-4" /></>
                )}
              </button>
            </form>
          )}
        </motion.section>

        {/* ══════════════════════════════════════════════
            FORM 2 — General Contact
        ══════════════════════════════════════════════ */}
        <motion.section
          initial={{ opacity: 0, y: 40 }}
          whileInView={{ opacity: 1, y: 0 }}
          viewport={{ once: true }}
          className="max-w-3xl mx-auto"
        >
          <div className="mb-8">
            <div className="flex items-center gap-3 mb-3">
              <div className="w-10 h-10 rounded-xl bg-cyan-500/10 border border-cyan-500/30 flex items-center justify-center">
                <MessageSquare className="w-5 h-5 text-cyan-400" />
              </div>
              <h2 className="text-3xl md:text-4xl font-black text-white uppercase tracking-tighter italic">{t('contact.general_title')}</h2>
            </div>
            <p className="text-zinc-400 text-sm">{t('contact.general_subtitle')}</p>
          </div>

          {contactSubmitted ? (
            <motion.div
              initial={{ opacity: 0, scale: 0.95 }}
              animate={{ opacity: 1, scale: 1 }}
              className="bg-zinc-900 border border-green-500/30 rounded-3xl p-10 text-center space-y-4"
            >
              <CheckCircle className="w-16 h-16 text-green-500 mx-auto" />
              <h3 className="text-2xl font-black text-white uppercase">{t('contact.contact_success_title')}</h3>
              <p className="text-zinc-400 text-sm max-w-md mx-auto">{t('contact.contact_success_desc')}</p>
            </motion.div>
          ) : (
            <form onSubmit={handleContactSubmit} className="bg-zinc-900 border border-zinc-800 rounded-3xl p-6 md:p-8 space-y-4">
              {contactError && (
                <div className="flex items-center gap-2 px-4 py-3 bg-red-500/10 border border-red-500/20 rounded-xl text-red-400 text-sm">
                  {contactError}
                </div>
              )}
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <FormInput id="contact-name" label={t('contact.your_name')} required placeholder={t('contact.your_name_ph')} value={contactForm.name} onChange={v => updateContact('name', v)} />
                <FormInput id="contact-email" label={t('contact.your_email')} required type="email" placeholder={t('contact.your_email_ph')} value={contactForm.email} onChange={v => updateContact('email', v)} />
                <FormInput id="contact-phone" label={t('contact.your_phone')} type="tel" placeholder={t('contact.your_phone_ph')} value={contactForm.phone} onChange={v => updateContact('phone', v)} />
                <FormSelect id="contact-subject" label={t('contact.subject')} required value={contactForm.subject} onChange={v => updateContact('subject', v)}>
                  <option value="">{t('contact.select_subject')}</option>
                  <option value="general">{t('contact.subj_general')}</option>
                  <option value="event">{t('contact.subj_event')}</option>
                  <option value="venue">{t('contact.subj_venue')}</option>
                  <option value="rules">{t('contact.subj_rules')}</option>
                  <option value="registration">{t('contact.subj_registration')}</option>
                  <option value="partnership">{t('contact.subj_partnership')}</option>
                  <option value="media">{t('contact.subj_media')}</option>
                  <option value="support">{t('contact.subj_support')}</option>
                  <option value="other">{t('contact.subj_other')}</option>
                </FormSelect>
              </div>
              <FormTextarea id="contact-message" label={t('contact.message')} required placeholder={t('contact.message_ph')} value={contactForm.message} onChange={v => updateContact('message', v)} rows={5} />

              <button
                type="submit"
                disabled={contactSubmitting}
                className="w-full flex items-center justify-center gap-2 px-8 py-4 bg-cyan-500 text-zinc-950 font-black uppercase tracking-widest text-sm rounded-2xl hover:bg-cyan-400 transition-all shadow-[0_0_60px_rgba(6,182,212,0.2)] hover:shadow-[0_0_80px_rgba(6,182,212,0.35)] hover:scale-[1.01] disabled:opacity-60 disabled:cursor-not-allowed"
              >
                {contactSubmitting ? (
                  <><Loader2 className="w-4 h-4 animate-spin" /> Sending...</>
                ) : (
                  <>{t('contact.send_message')} <Send className="w-4 h-4" /></>
                )}
              </button>
            </form>
          )}
        </motion.section>
      </div>
    </div>
  );
}
