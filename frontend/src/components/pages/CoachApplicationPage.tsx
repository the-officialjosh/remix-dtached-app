import React, { useState, useEffect, useCallback } from 'react';
import { motion } from 'motion/react';
import type { LucideIcon } from 'lucide-react';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import {
  ClipboardCheck, Send, CheckCircle, XCircle, Clock,
  User, Mail, Phone, MapPin, Globe, FileText, Trophy, ArrowLeft, RefreshCw, ArrowRight
} from 'lucide-react';
import { API_URL as API } from '../../lib/api';

interface Props {
  onBack: () => void;
}

export default function CoachApplicationPage({ onBack }: Props) {
  const { user, token, refreshUser } = useAuth();
  const { t } = useLanguage();
  const [appStatus, setAppStatus] = useState<any>(null);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState(false);
  const [refreshing, setRefreshing] = useState(false);

  const [form, setForm] = useState({
    fullName: `${user?.firstName || ''} ${user?.lastName || ''}`.trim(),
    email: user?.email || '',
    phone: '',
    teamName: '',
    leagueOrOrg: '',
    city: '',
    socialOrWebsite: '',
    notes: '',
  });

  const checkStatus = useCallback(async () => {
    try {
      const res = await fetch(`${API}/coach-applications/me`, {
        headers: { Authorization: `Bearer ${token}` }
      });
      if (res.ok) {
        const data = await res.json();
        setAppStatus(prev => {
          // If status changed to APPROVED, refresh auth context
          if (prev?.status === 'APPLIED' && data.status === 'APPROVED') {
            refreshUser();
          }
          return data;
        });
      }
    } catch (err) { console.warn('Failed to check application status:', (err as Error).message); }
  }, [token, refreshUser]);

  // Initial load
  useEffect(() => {
    checkStatus().finally(() => setLoading(false));
  }, [checkStatus]);

  // Poll for status changes every 30s while APPLIED
  useEffect(() => {
    if (!appStatus || appStatus.status !== 'APPLIED') return;
    const interval = setInterval(checkStatus, 30000);
    return () => clearInterval(interval);
  }, [appStatus?.status, checkStatus]);

  const handleRefresh = async () => {
    setRefreshing(true);
    await checkStatus();
    setRefreshing(false);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const res = await fetch(`${API}/coach-applications`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify(form),
      });
      if (res.ok) {
        setSuccess(true);
        setAppStatus({ status: 'APPLIED' });
      } else {
        const data = await res.json();
        setError(data.message || data.error || 'Failed to submit application');
      }
    } catch {
      setError(t('coach_app.network_error'));
    } finally {
      setSubmitting(false);
    }
  };

  const update = (field: string, value: string) =>
    setForm(prev => ({ ...prev, [field]: value }));

  if (loading) {
    return (
      <div className="flex justify-center py-16">
        <div className="w-8 h-8 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
      </div>
    );
  }

  // Already submitted — show status
  if (appStatus && appStatus.status !== 'NONE') {
    return (
      <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} className="flex items-center justify-center min-h-[60vh]">
        <div className="w-full max-w-md text-center">
          <div className="bg-zinc-900 border border-zinc-800 rounded-3xl p-8 space-y-6">
            {appStatus.status === 'APPLIED' && (
              <>
                <Clock className="w-16 h-16 text-yellow-500 mx-auto" />
                <h2 className="text-2xl font-black text-white uppercase tracking-tighter italic">{t('coach_app.submitted')}</h2>
                <p className="text-sm text-zinc-400">{t('coach_app.submitted_desc')}</p>
                {appStatus.teamName && (
                  <p className="text-xs text-zinc-500">{t('coach_app.team_name')}: <strong className="text-white">{appStatus.teamName}</strong></p>
                )}
                <button
                  onClick={handleRefresh}
                  disabled={refreshing}
                  className="inline-flex items-center gap-1.5 px-4 py-2 bg-zinc-800 text-zinc-300 text-xs font-bold uppercase rounded-xl hover:bg-zinc-700 transition-all disabled:opacity-50"
                >
                  <RefreshCw className={`w-3.5 h-3.5 ${refreshing ? 'animate-spin' : ''}`} />
                  {t('coach_app.check_status')}
                </button>
                <p className="text-[10px] text-zinc-600">{t('coach_app.auto_check')}</p>
              </>
            )}
            {appStatus.status === 'UNDER_REVIEW' && (
              <>
                <Clock className="w-16 h-16 text-blue-400 mx-auto" />
                <h2 className="text-2xl font-black text-white uppercase tracking-tighter italic">{t('coach_app.under_review')}</h2>
                <p className="text-sm text-zinc-400">{t('coach_app.under_review_desc')}</p>
              </>
            )}
            {appStatus.status === 'APPROVED' && (
              <>
                <CheckCircle className="w-16 h-16 text-green-400 mx-auto" />
                <h2 className="text-2xl font-black text-white uppercase tracking-tighter italic">{t('coach_app.approved')}</h2>
                <p className="text-sm text-zinc-400">{t('coach_app.approved_desc')}</p>
                <button
                  onClick={() => refreshUser()}
                  className="inline-flex items-center gap-2 px-6 py-3 bg-yellow-500 text-black font-black uppercase tracking-widest text-xs rounded-xl hover:bg-yellow-400 transition-all"
                >
                  {t('coach_app.go_dashboard')} <ArrowRight className="w-3.5 h-3.5" />
                </button>
              </>
            )}
            {appStatus.status === 'REJECTED' && (
              <>
                <XCircle className="w-16 h-16 text-red-400 mx-auto" />
                <h2 className="text-2xl font-black text-white uppercase tracking-tighter italic">{t('coach_app.declined')}</h2>
                <p className="text-sm text-zinc-400">{t('coach_app.declined_desc')}</p>
                {appStatus.adminNotes && (
                  <p className="text-xs text-zinc-500 bg-zinc-800 p-3 rounded-xl">{appStatus.adminNotes}</p>
                )}
              </>
            )}

            <button
              onClick={onBack}
              className="inline-flex items-center gap-1.5 text-sm text-zinc-400 hover:text-yellow-500 transition-colors"
            >
              <ArrowLeft className="w-3.5 h-3.5" /> {t('coach_app.back_role')}
            </button>
          </div>
        </div>
      </motion.div>
    );
  }

  // Application form
  return (
    <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} className="flex items-center justify-center min-h-[60vh]">
      <div className="w-full max-w-lg">
        <div className="text-center mb-6">
          <div className="inline-flex items-center justify-center w-14 h-14 rounded-2xl bg-yellow-500/10 border border-yellow-500/20 mb-3">
            <ClipboardCheck className="w-7 h-7 text-yellow-500" />
          </div>
          <h1 className="text-2xl font-black text-white tracking-tight">{t('coach_app.title')}</h1>
          <p className="text-zinc-500 mt-1 text-sm">{t('coach_app.subtitle')}</p>
        </div>

        <form onSubmit={handleSubmit} className="bg-zinc-900 border border-zinc-800 rounded-3xl p-6 space-y-4">
          {error && (
            <div className="flex items-center gap-2 px-4 py-3 bg-red-500/10 border border-red-500/20 rounded-xl text-red-400 text-sm">
              {error}
            </div>
          )}

          <FormInput icon={User} label={t('coach_app.full_name')} value={form.fullName} onChange={v => update('fullName', v)} required />
          <FormInput icon={Mail} label={t('common.email')} type="email" value={form.email} onChange={v => update('email', v)} required />
          <FormInput icon={Phone} label={t('coach_app.phone')} value={form.phone} onChange={v => update('phone', v)} />
          <FormInput icon={Trophy} label={t('coach_app.team_name')} value={form.teamName} onChange={v => update('teamName', v)} required />
          <FormInput icon={FileText} label={t('coach_app.league')} value={form.leagueOrOrg} onChange={v => update('leagueOrOrg', v)} />
          <FormInput icon={MapPin} label={t('coach_app.city')} value={form.city} onChange={v => update('city', v)} />
          <FormInput icon={Globe} label={t('coach_app.social')} value={form.socialOrWebsite} onChange={v => update('socialOrWebsite', v)} />

          <div>
            <label className="block text-[10px] font-bold text-zinc-400 uppercase tracking-widest mb-1.5">
              {t('coach_app.purpose')}
            </label>
            <textarea
              value={form.notes}
              onChange={e => update('notes', e.target.value)}
              rows={3}
              className="w-full bg-zinc-800 border border-zinc-700 rounded-xl px-4 py-3 text-sm text-white placeholder-zinc-600 resize-none focus:border-yellow-500/50 focus:outline-none transition-colors"
            />
          </div>

          <button
            type="submit"
            disabled={submitting}
            className="w-full py-3 bg-yellow-500 text-black font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50 flex items-center justify-center gap-2"
          >
            <Send className="w-4 h-4" />
            {submitting ? t('coach_app.submitting') : t('coach_app.submit')}
          </button>

          <button
            type="button"
            onClick={onBack}
            className="w-full text-center text-sm text-zinc-500 hover:text-yellow-500 transition-colors"
          >
            {t('coach_app.back_role')}
          </button>
        </form>
      </div>
    </motion.div>
  );
}

function FormInput({ icon: Icon, label, value, onChange, type = 'text', required, placeholder }: {
  icon: LucideIcon; label: string; value: string; onChange: (v: string) => void;
  type?: string; required?: boolean; placeholder?: string;
}) {
  return (
    <div>
      <label className="block text-[10px] font-bold text-zinc-400 uppercase tracking-widest mb-1.5">{label}</label>
      <div className="relative">
        <Icon className="absolute left-3.5 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
        <input
          type={type}
          value={value}
          onChange={e => onChange(e.target.value)}
          required={required}
          placeholder={placeholder}
          className="w-full pl-11 pr-4 py-3 bg-zinc-800 border border-zinc-700 rounded-xl text-sm text-white placeholder-zinc-600 focus:border-yellow-500/50 focus:outline-none transition-colors"
        />
      </div>
    </div>
  );
}
