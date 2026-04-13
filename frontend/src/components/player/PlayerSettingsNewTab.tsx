import React, { useState, useRef, useEffect } from 'react';
import type { Player, Team } from '../../types';
import {
  ClipboardList, FileSignature, Shield, Bell, AlertTriangle,
  CheckCircle, Sparkles, Download, Eye,
  type LucideIcon,
} from 'lucide-react';
import { cn } from '../../lib/utils';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import { API_URL as API } from '../../lib/api';
import { useOnboarding } from '../../lib/onboarding/useOnboarding';

import DigitalPlayerCard from './DigitalPlayerCard';
import html2canvas from 'html2canvas';

export interface PlayerSettingsNewTabProps {
  player: Player;
  token: string | null;
  teamDetails?: Team | null;
  onRefresh: () => void;
  onNavigate: (tab: string) => void;
}

export default function PlayerSettingsNewTab({ player, token, teamDetails, onRefresh, onNavigate }: PlayerSettingsNewTabProps) {
  const { user } = useAuth();
  const { t } = useLanguage();
  const { replayTour, state: onboardingState } = useOnboarding();

  const [downloading, setDownloading] = useState(false);
  const [error, setError] = useState('');
  const cardDownloadRef = useRef<HTMLDivElement>(null);

  // Free agent visibility toggle
  const [faVisible, setFaVisible] = useState(player.freeAgentVisible ?? false);
  const [faSaving, setFaSaving] = useState(false);

  useEffect(() => {
    setFaVisible(player.freeAgentVisible ?? false);
  }, [player.freeAgentVisible]);

  const handleFaVisibilityToggle = async () => {
    const next = !faVisible;
    setFaVisible(next);
    setFaSaving(true);
    try {
      const res = await fetch(`${API}/players/me/free-agent-visibility`, {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({ visible: next }),
      });
      if (!res.ok) {
        setFaVisible(!next); // revert on failure
      } else {
        onRefresh();
      }
    } catch {
      setFaVisible(!next);
    } finally {
      setFaSaving(false);
    }
  };

  // Notification toggles — save inline
  const [notifyEventEligibility, setNotifyEventEligibility] = useState(user?.notifyEventEligibility ?? true);
  const [notifyRosterLocks, setNotifyRosterLocks] = useState(user?.notifyRosterLocks ?? true);
  const [notifySaving, setNotifySaving] = useState(false);

  const saveNotificationPrefs = async (field: string, value: boolean) => {
    setNotifySaving(true);
    try {
      const res = await fetch(`${API}/my/profile`, {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({ [field]: value }),
      });
      if (!res.ok) throw new Error('Failed to save');
      onRefresh();
    } catch {
      /* silently fail — toggle will revert on next refresh */
    } finally {
      setNotifySaving(false);
    }
  };

  const handleToggle = (field: 'notifyEventEligibility' | 'notifyRosterLocks') => {
    if (field === 'notifyEventEligibility') {
      const next = !notifyEventEligibility;
      setNotifyEventEligibility(next);
      saveNotificationPrefs(field, next);
    } else {
      const next = !notifyRosterLocks;
      setNotifyRosterLocks(next);
      saveNotificationPrefs(field, next);
    }
  };

  const handleDownloadCard = async () => {
    if (!cardDownloadRef.current) {
      setError(t('player.download_failed') || 'Failed to download card.');
      return;
    }
    setDownloading(true);
    setError('');
    try {
      const canvas = await html2canvas(cardDownloadRef.current, {
        backgroundColor: '#000',
        scale: 2,
        useCORS: true,
        allowTaint: true,
        logging: false,
      });
      const link = document.createElement('a');
      link.download = `${player.firstName || 'player'}-${player.lastName || 'card'}-dtached.png`;
      link.href = canvas.toDataURL('image/png');
      link.click();
    } catch (err) {
      console.error('[PlayerCard] html2canvas download failed:', err);
      setError(t('player.download_failed') || 'Failed to download card.');
    } finally {
      setDownloading(false);
    }
  };

  const SectionHeader = ({ icon: Icon, title, desc }: { icon: LucideIcon; title: string; desc: string }) => (
    <div className="flex items-center gap-3 pb-4 border-b border-zinc-800/50">
      <div className="p-2 rounded-xl bg-yellow-500/10 border border-yellow-500/20">
        <Icon className="w-4 h-4 text-yellow-500" />
      </div>
      <div>
        <h4 className="text-sm font-bold text-white uppercase tracking-widest">{title}</h4>
        <p className="text-[10px] text-zinc-500 mt-0.5">{desc}</p>
      </div>
    </div>
  );

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex items-center gap-3">
        <div className="p-2 rounded-xl bg-yellow-500/10 border border-yellow-500/20">
          <ClipboardList className="w-5 h-5 text-yellow-500" />
        </div>
        <div>
          <h3 className="text-xl font-black text-white uppercase tracking-tighter">{t('player.tab.essentials')}</h3>
          <p className="text-[10px] text-zinc-600 uppercase tracking-widest font-bold">Event prep, waivers & preferences</p>
        </div>
      </div>

      {/* Event Requirements — TOP, prominent amber accent */}
      <section className="relative overflow-hidden bg-amber-500/5 backdrop-blur-sm border border-amber-500/20 rounded-2xl p-6 space-y-5">
        <div className="absolute top-0 left-0 right-0 h-1 bg-gradient-to-r from-amber-500 via-yellow-400 to-amber-500" />
        <div className="flex items-center gap-3 pb-4 border-b border-amber-500/15">
          <div className="p-2.5 rounded-xl bg-amber-500/15 border border-amber-500/25">
            <Shield className="w-5 h-5 text-amber-400" />
          </div>
          <div>
            <h4 className="text-sm font-black text-amber-400 uppercase tracking-widest">Event Day Checklist</h4>
            <p className="text-[10px] text-zinc-500 mt-0.5">Don't forget these on game day</p>
          </div>
        </div>
        <div className="space-y-3">
          <div className="flex items-center gap-3 p-4 bg-amber-500/8 rounded-xl border border-amber-500/15">
            <AlertTriangle className="w-5 h-5 text-amber-400 shrink-0" />
            <div>
              <p className="text-sm font-bold text-white">Government-issued photo ID</p>
              <p className="text-xs text-zinc-400 mt-0.5">Required at check-in for age verification. Bring it to every event.</p>
            </div>
          </div>
          <div className="flex items-center gap-3 p-4 bg-amber-500/8 rounded-xl border border-amber-500/15">
            <FileSignature className="w-5 h-5 text-amber-400 shrink-0" />
            <div>
              <p className="text-sm font-bold text-white">Medical waiver</p>
              <p className="text-xs text-zinc-400 mt-0.5">Must be signed before participation. See the Medical Waiver section below.</p>
            </div>
          </div>
        </div>
      </section>

      {/* Medical Waiver */}
      <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
        <SectionHeader icon={FileSignature} title="Medical Waiver" desc="Required medical and liability forms" />
        {player.waiverStatus === 'SIGNED' ? (
          <div className="flex items-center gap-3 p-4 bg-green-500/10 border border-green-500/20 rounded-xl">
            <CheckCircle className="w-5 h-5 text-green-400 shrink-0" />
            <div>
              <p className="text-sm font-bold text-green-400 uppercase tracking-wider">Medical waiver signed</p>
              <p className="text-xs text-zinc-500 mt-0.5">Your medical waiver and liability release are on file.</p>
            </div>
          </div>
        ) : (
          <div className="space-y-4">
            <div className="flex items-center gap-3 p-4 bg-yellow-500/10 border border-yellow-500/20 rounded-xl">
              <AlertTriangle className="w-5 h-5 text-yellow-500 shrink-0" />
              <div>
                <p className="text-sm font-bold text-yellow-500 uppercase tracking-wider">
                  {player.waiverStatus === 'SENT' ? 'Waiver awaiting signature' : 'Medical waiver not signed'}
                </p>
                <p className="text-xs text-zinc-500 mt-0.5">
                  {player.waiverStatus === 'DECLINED'
                    ? 'You previously declined the waiver. Please sign to participate in events.'
                    : 'You must sign the medical waiver and liability release to participate in events.'}
                </p>
              </div>
            </div>
            <button
              type="button"
              onClick={async () => {
                try {
                  const res = await fetch(`${API}/docusign/sign?returnPath=/dashboard`, {
                    method: 'POST',
                    headers: { Authorization: `Bearer ${token}` }
                  });
                  const data = await res.json();
                  if (data.signingUrl) {
                    window.location.href = data.signingUrl;
                  }
                } catch { /* silently fail */ }
              }}
              className="w-full py-3 bg-yellow-500 text-black font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 hover:shadow-lg hover:shadow-yellow-500/20 transition-all text-sm"
            >
              {player.waiverStatus === 'SENT' ? 'Continue Signing' : 'Sign Now'}
            </button>
          </div>
        )}
      </section>

      {/* Download Player Card — with visible preview */}
      <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-4">
        <SectionHeader icon={Download} title={t('player.download_card_title')} desc={t('player.download_card_desc')} />
        {error && (
          <div className="flex items-center gap-2 p-3 bg-red-500/10 border border-red-500/20 rounded-xl text-red-400 text-xs">
            <AlertTriangle className="w-4 h-4 flex-shrink-0" /> {error}
          </div>
        )}
        <div className="flex flex-col sm:flex-row items-center gap-5">
          {/* Card preview */}
          <div className="w-full sm:w-[220px] shrink-0 rounded-xl overflow-hidden border border-zinc-700/40 shadow-lg shadow-black/30">
            <div className="transform scale-[0.58] origin-top-left w-[380px]" style={{ height: 'auto', marginBottom: '-42%' }}>
              <DigitalPlayerCard player={player} teamLogoUrl={teamDetails?.logo || teamDetails?.logoUrl} />
            </div>
          </div>
          {/* Download action */}
          <div className="flex-1 w-full space-y-3">
            <p className="text-xs text-zinc-400">Preview your player card above. Download the high-res version to share on social media.</p>
            <button
              type="button"
              onClick={handleDownloadCard}
              disabled={downloading}
              className="w-full flex items-center justify-center gap-2 py-3 bg-yellow-500/10 border border-yellow-500/20 text-yellow-500 font-black text-xs uppercase tracking-widest rounded-xl hover:bg-yellow-500/20 transition-all disabled:opacity-50"
            >
              <Download className="w-4 h-4" />
              {downloading ? t('player.downloading') : t('player.download_card_btn')}
            </button>
          </div>
        </div>
        {/* Hidden render target for html2canvas (full-res capture) */}
        <div ref={cardDownloadRef} className="fixed -left-[9999px] top-0 w-[380px] z-[-1]" aria-hidden="true">
          <DigitalPlayerCard player={player} teamLogoUrl={teamDetails?.logo || teamDetails?.logoUrl} />
        </div>
      </section>

      {/* Notifications */}
      <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
        <SectionHeader icon={Bell} title="Notifications" desc="Control what alerts you receive" />
        <div className="space-y-1">
          {[
            { label: 'Event eligibility changes', field: 'notifyEventEligibility' as const, value: notifyEventEligibility },
            { label: 'Team roster locks', field: 'notifyRosterLocks' as const, value: notifyRosterLocks },
          ].map(({ label, field, value }) => (
            <div key={field} className="flex items-center justify-between py-3 border-b border-zinc-800/50 last:border-b-0">
              <span className="text-sm text-zinc-300 font-medium">{label}</span>
              <button
                type="button"
                onClick={() => handleToggle(field)}
                disabled={notifySaving}
                className={cn(
                  'flex items-center gap-2 px-3.5 py-1.5 rounded-xl text-[10px] font-bold uppercase tracking-wider transition-all',
                  value
                    ? 'bg-green-500/10 text-green-400 border border-green-500/20'
                    : 'bg-red-500/10 text-red-400 border border-red-500/20'
                )}
              >
                {value ? 'Enabled' : 'Disabled'}
              </button>
            </div>
          ))}
        </div>
      </section>

      {/* Free Agent Visibility */}
      {!player.teamName && (
        <section className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
          <SectionHeader icon={Eye} title={t('player.fa_visibility')} desc={t('player.fa_visibility_desc')} />
          <div className="flex items-center justify-between py-3">
            <div className="flex-1 min-w-0 pr-4">
              <p className="text-sm text-zinc-300 font-medium">{t('player.fa_visibility')}</p>
              <p className="text-xs text-zinc-500 mt-1">{t('player.fa_visibility_desc')}</p>
            </div>
            <button
              type="button"
              onClick={handleFaVisibilityToggle}
              disabled={faSaving}
              className={cn(
                'relative inline-flex h-7 w-12 items-center rounded-full transition-colors duration-200 focus:outline-none shrink-0',
                faVisible ? 'bg-yellow-500' : 'bg-zinc-700'
              )}
            >
              <span
                className={cn(
                  'inline-block h-5 w-5 rounded-full bg-white shadow-sm transition-transform duration-200',
                  faVisible ? 'translate-x-6' : 'translate-x-1'
                )}
              />
            </button>
          </div>
        </section>
      )}

      {/* Replay Tutorial */}
      <section className="bg-zinc-900/40 backdrop-blur-sm border border-yellow-500/20 rounded-2xl p-6 space-y-4">
        <SectionHeader icon={Sparkles} title={t('onboarding.replay')} desc={t('onboarding.replay_desc')} />
        <div className="flex items-center justify-between">
          <div className="text-xs text-zinc-400">
            {onboardingState.status === 'completed' && (
              <span className="flex items-center gap-1.5 text-green-400">
                <CheckCircle className="w-3.5 h-3.5" /> {t('onboarding.finish')}
              </span>
            )}
            {onboardingState.status === 'skipped' && (
              <span className="text-zinc-500">{t('onboarding.skip')}</span>
            )}
            {(onboardingState.status === 'never_started' || onboardingState.status === 'in_progress') && (
              <span className="text-yellow-500">{t('onboarding.start_tour')}</span>
            )}
          </div>
          <button
            type="button"
            onClick={() => { onNavigate('home'); setTimeout(() => replayTour(), 100); }}
            className="flex items-center gap-2 px-4 py-2 bg-yellow-500/10 border border-yellow-500/20 rounded-xl text-xs font-bold text-yellow-500 hover:bg-yellow-500/20 transition-all"
          >
            <Sparkles className="w-3.5 h-3.5" /> {t('onboarding.replay')}
          </button>
        </div>
      </section>
    </div>
  );
}
