import React, { useState } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import type { Player, Team, TeamJoinRequest, EventRegistration } from '../../types';
import {
  Users, AlertTriangle, CheckCircle, Lock, Unlock, Calendar,
  ChevronRight, Shield, UserPlus, Fingerprint, MapPin,
} from 'lucide-react';
import { cn } from '../../lib/utils';
import { useLanguage } from '../../lib/LanguageContext';
import { useAuth } from '../../lib/AuthContext';
import { API_URL as API } from '../../lib/api';

// ═══════════════════════════════════════════════════════════════════════════════
// PLAYER TEAM TAB — Team Hub + Events (merged)
// Team info, roster, division filtering, event registrations
// ═══════════════════════════════════════════════════════════════════════════════

export interface PlayerTeamTabProps {
  player: Player;
  teamDetails: Team | null;
  teamRequests: TeamJoinRequest[];
  registrations?: EventRegistration[];
}

// ── Glass utility ─────────────────────────────────────────────────────────────
const glass = 'bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl';

// ── Stagger helper ────────────────────────────────────────────────────────────
const sectionIn = (i: number) => ({
  initial: { opacity: 0, y: 20 } as const,
  animate: { opacity: 1, y: 0 } as const,
  transition: { delay: i * 0.07, duration: 0.45, ease: [0.25, 0.46, 0.45, 0.94] as const },
});

// ═══════════════════════════════════════════════════════════════════════════════
// FREE AGENT VIEW — VIP access code entry
// ═══════════════════════════════════════════════════════════════════════════════

function FreeAgentView({
  player, teamRequests, registrations = [],
}: {
  player: Player;
  teamRequests: TeamJoinRequest[];
  registrations: EventRegistration[];
}) {
  const { t } = useLanguage();
  const { token } = useAuth();
  const [inviteCode, setInviteCode] = useState('');
  const [joining, setJoining] = useState(false);
  const [joinMsg, setJoinMsg] = useState('');
  const [joinError, setJoinError] = useState('');

  const handleJoin = async () => {
    if (!inviteCode.trim() || !token) return;
    setJoining(true);
    setJoinError('');
    setJoinMsg('');
    try {
      const res = await fetch(`${API}/invites/${encodeURIComponent(inviteCode.trim().toUpperCase())}/redeem`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
      });
      if (!res.ok) {
        const data = await res.json().catch(() => ({}));
        throw new Error(data.message || data.error || 'Invalid invite code');
      }
      const data = await res.json();
      setJoinMsg(data.message || 'Joined team!');
    } catch (err: unknown) {
      setJoinError(err instanceof Error ? err.message : 'Failed to join team');
    }
    setJoining(false);
  };

  return (
    <div className="space-y-6">
      {/* ── Free Agent Hero ────────────────────────────────────────────────── */}
      <motion.div {...sectionIn(0)} className="relative overflow-hidden">
        {/* Ambient glow */}
        <div className="absolute -top-20 left-1/2 -translate-x-1/2 w-[400px] h-[180px] rounded-full blur-[100px] opacity-10 bg-yellow-500 pointer-events-none" />

        <div className={cn(glass, 'relative p-6')}>
          <div className="flex items-center gap-4">
            <div className="w-12 h-12 rounded-2xl bg-gradient-to-br from-yellow-500/20 to-orange-500/10 border border-yellow-500/20 flex items-center justify-center">
              <UserPlus className="w-6 h-6 text-yellow-500" />
            </div>
            <div>
              <h3 className="text-xl font-black text-white uppercase italic tracking-tighter">
                {t('player.free_agent_title')}
              </h3>
              <p className="text-xs text-zinc-500 font-medium mt-0.5">
                {t('player.free_agent_subtitle')}
              </p>
            </div>
          </div>
        </div>
      </motion.div>

      {/* ── VIP Access Code Card ───────────────────────────────────────────── */}
      <motion.section {...sectionIn(1)} className="relative">
        {/* Subtle border glow on focus-within */}
        <div className={cn(
          glass,
          'relative overflow-hidden p-6 space-y-6',
          'ring-1 ring-transparent focus-within:ring-yellow-500/20 transition-all duration-500',
        )}>
          {/* Decorative corner accents */}
          <div className="absolute top-0 left-0 w-16 h-16 border-t-2 border-l-2 border-yellow-500/15 rounded-tl-2xl pointer-events-none" />
          <div className="absolute bottom-0 right-0 w-16 h-16 border-b-2 border-r-2 border-yellow-500/15 rounded-br-2xl pointer-events-none" />

          {/* Header */}
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-gradient-to-br from-yellow-500/15 to-yellow-600/5 border border-yellow-500/20 flex items-center justify-center">
              <Fingerprint className="w-5 h-5 text-yellow-500" />
            </div>
            <div>
              <p className="text-sm font-black text-white uppercase tracking-widest">
                {t('player.vip_access')}
              </p>
              <p className="text-[10px] text-zinc-500 mt-0.5 font-medium">
                {t('player.vip_access_desc')}
              </p>
            </div>
          </div>

          {/* Input row */}
          <div className="space-y-3">
            <div className="relative">
              <input
                placeholder={t('player.enter_access_code')}
                value={inviteCode}
                onChange={e => setInviteCode(e.target.value)}
                onKeyDown={e => e.key === 'Enter' && handleJoin()}
                className={cn(
                  'w-full bg-black/40 border-2 border-zinc-700/40 px-5 py-4 rounded-xl',
                  'text-lg text-white font-mono uppercase tracking-[0.3em] text-center',
                  'placeholder:text-zinc-700 placeholder:tracking-[0.15em] placeholder:text-sm placeholder:normal-case',
                  'focus:outline-none focus:border-yellow-500/40 focus:shadow-[0_0_30px_rgba(234,179,8,0.06)]',
                  'transition-all duration-300',
                )}
              />
              {/* Scan line animation */}
              {inviteCode && (
                <motion.div
                  className="absolute bottom-0 left-4 right-4 h-px bg-gradient-to-r from-transparent via-yellow-500/40 to-transparent"
                  initial={{ opacity: 0 }}
                  animate={{ opacity: [0, 1, 0] }}
                  transition={{ duration: 2, repeat: Infinity, ease: 'easeInOut' }}
                />
              )}
            </div>
            <button
              onClick={handleJoin}
              disabled={joining || !inviteCode.trim()}
              className={cn(
                'w-full py-3.5 font-black text-xs uppercase tracking-widest rounded-xl transition-all duration-300',
                'bg-gradient-to-r from-yellow-500 to-yellow-400 text-black',
                'hover:from-yellow-400 hover:to-yellow-300',
                'disabled:opacity-30 disabled:cursor-not-allowed',
                'shadow-[0_0_30px_rgba(234,179,8,0.12)]',
                'hover:shadow-[0_0_40px_rgba(234,179,8,0.2)]',
              )}
            >
              {joining ? t('player.joining') : t('player.activate')}
            </button>
          </div>

          {/* Messages */}
          <AnimatePresence>
            {joinMsg && (
              <motion.div
                initial={{ opacity: 0, y: 8, scale: 0.98 }}
                animate={{ opacity: 1, y: 0, scale: 1 }}
                exit={{ opacity: 0, scale: 0.98 }}
                className="flex items-center gap-3 p-4 bg-emerald-500/8 border border-emerald-500/20 rounded-xl"
              >
                <CheckCircle className="w-5 h-5 text-emerald-400 shrink-0" />
                <p className="text-sm text-emerald-400 font-bold">{joinMsg}</p>
              </motion.div>
            )}
            {joinError && (
              <motion.div
                initial={{ opacity: 0, y: 8, scale: 0.98 }}
                animate={{ opacity: 1, y: 0, scale: 1 }}
                exit={{ opacity: 0, scale: 0.98 }}
                className="flex items-center gap-3 p-4 bg-red-500/8 border border-red-500/20 rounded-xl"
              >
                <AlertTriangle className="w-4 h-4 text-red-400 shrink-0" />
                <p className="text-sm text-red-400 font-medium">{joinError}</p>
              </motion.div>
            )}
          </AnimatePresence>
        </div>
      </motion.section>

      {/* Pending requests */}
      {teamRequests.length > 0 && (
        <motion.section {...sectionIn(2)}>
          <div className={cn(glass, 'p-4 border-l-[3px] border-l-blue-500')}>
            <p className="text-sm text-blue-400 font-bold">
              {teamRequests.length} pending team request{teamRequests.length > 1 ? 's' : ''}
            </p>
          </div>
        </motion.section>
      )}

      {/* Events for free agent */}
      <EventsSection registrations={registrations} hasTeam={false} />
    </div>
  );
}

// ═══════════════════════════════════════════════════════════════════════════════
// EVENTS SECTION — Shared between free agent and team views
// ═══════════════════════════════════════════════════════════════════════════════

function EventsSection({
  registrations = [],
  hasTeam,
}: {
  registrations: EventRegistration[];
  hasTeam: boolean;
}) {
  const { t } = useLanguage();

  return (
    <motion.section {...sectionIn(4)}>
      <div className={cn(glass, 'p-5')}>
        {/* Section header */}
        <div className="flex items-center justify-between mb-4">
          <div className="flex items-center gap-2.5">
            <div className="w-7 h-7 rounded-lg bg-yellow-500/10 flex items-center justify-center">
              <Calendar className="w-3.5 h-3.5 text-yellow-500" />
            </div>
            <h3 className="text-sm font-black uppercase italic tracking-tighter text-white">
              {t('player.upcoming_events')}
            </h3>
          </div>
          <span className="text-[10px] font-bold text-zinc-600 uppercase tracking-wide tabular-nums">
            {registrations.length} {registrations.length === 1 ? 'event' : t('player.events_count')}
          </span>
        </div>

        {registrations.length === 0 ? (
          <div className="flex flex-col items-center justify-center py-10 gap-3">
            <div className="w-14 h-14 rounded-2xl bg-zinc-800/40 border border-zinc-700/20 flex items-center justify-center">
              <Calendar className="w-6 h-6 text-zinc-700" />
            </div>
            <p className="text-sm text-zinc-500 font-bold">
              {t('player.no_events')}
            </p>
            <p className="text-[10px] text-zinc-600 max-w-[280px] text-center leading-relaxed">
              {hasTeam ? t('player.no_events_team') : t('player.no_events_free')}
            </p>
          </div>
        ) : (
          <div className="space-y-2.5">
            {registrations.map((reg: EventRegistration, index: number) => {
              const isConfirmed = reg.status === 'CONFIRMED' || reg.paymentStatus === 'PAID';

              return (
                <motion.div
                  key={reg.id}
                  initial={{ opacity: 0, x: -16 }}
                  animate={{ opacity: 1, x: 0 }}
                  transition={{ delay: 0.1 + index * 0.05, duration: 0.35 }}
                  className={cn(
                    'relative p-4 rounded-xl border transition-all duration-200',
                    'bg-zinc-900/50 hover:bg-zinc-800/40',
                    isConfirmed
                      ? 'border-emerald-500/20'
                      : hasTeam ? 'border-amber-500/15' : 'border-yellow-500/15'
                  )}
                >
                  <div className="flex items-start justify-between gap-3">
                    <div className="min-w-0 flex-1">
                      <p className="text-sm font-bold text-white truncate">
                        {reg.eventName || 'Event'}
                      </p>
                      <div className="flex items-center gap-2 mt-1.5">
                        <span className="text-[10px] text-zinc-500 font-bold uppercase tracking-wider">
                          {reg.divisionName || 'Open'}
                        </span>
                        {reg.teamName && (
                          <>
                            <span className="w-1 h-1 rounded-full bg-zinc-700" />
                            <span className="text-[10px] text-zinc-500 font-bold">{reg.teamName}</span>
                          </>
                        )}
                      </div>
                    </div>

                    {/* Status indicator */}
                    <div className={cn(
                      'flex items-center gap-1.5 text-[9px] font-black uppercase tracking-wider shrink-0',
                      isConfirmed ? 'text-emerald-400' : !hasTeam ? 'text-yellow-500' : 'text-amber-400'
                    )}>
                      <span className={cn(
                        'w-1.5 h-1.5 rounded-full',
                        isConfirmed ? 'bg-emerald-400' : !hasTeam ? 'bg-yellow-500' : 'bg-amber-400'
                      )} />
                      {isConfirmed
                        ? t('player.confirmed')
                        : !hasTeam ? t('player.join_team_status') : t('player.pending_status')}
                    </div>
                  </div>

                  {/* Subtle bottom accent line */}
                  <div className={cn(
                    'absolute bottom-0 left-4 right-4 h-px',
                    isConfirmed
                      ? 'bg-gradient-to-r from-transparent via-emerald-500/20 to-transparent'
                      : 'bg-gradient-to-r from-transparent via-zinc-700/30 to-transparent'
                  )} />
                </motion.div>
              );
            })}
          </div>
        )}
      </div>
    </motion.section>
  );
}

// ═══════════════════════════════════════════════════════════════════════════════
// MAIN COMPONENT — Team Hub
// ═══════════════════════════════════════════════════════════════════════════════

export default function PlayerTeamTab({
  player, teamDetails, teamRequests, registrations = [],
}: PlayerTeamTabProps) {
  const { t } = useLanguage();
  const teamName = player.teamName;

  // Division filtering
  const playerDivision = player.divisionName || player.division || '';
  const [selectedDiv, setSelectedDiv] = useState<string>(playerDivision);

  const allDivisions = React.useMemo(() => {
    if (!teamDetails?.roster) return [];
    return Array.from(new Set(
      teamDetails.roster.map((rp: Player) => rp.divisionName || rp.division).filter(Boolean)
    )) as string[];
  }, [teamDetails?.roster]);

  const filteredRoster = React.useMemo(() => {
    if (!teamDetails?.roster) return [];
    if (!selectedDiv) return teamDetails.roster;
    return teamDetails.roster.filter(
      (rp: Player) => (rp.divisionName || rp.division) === selectedDiv
    );
  }, [teamDetails?.roster, selectedDiv]);

  // ── Free agent? Show join flow ──────────────────────────────────────────────
  if (!teamName) {
    return (
      <FreeAgentView
        player={player}
        teamRequests={teamRequests}
        registrations={registrations}
      />
    );
  }

  // ── On a team: full hub ─────────────────────────────────────────────────────
  return (
    <div className="space-y-6">

      {/* ═══════════════════════════════════════════════════════════════════════
          1. TEAM HERO — Dramatic identity display
          ═══════════════════════════════════════════════════════════════════════ */}
      <motion.section {...sectionIn(0)} className="relative overflow-hidden">
        {/* Multi-layer ambient glow */}
        <div className="absolute -top-20 left-1/2 -translate-x-1/2 w-[400px] h-[200px] rounded-full blur-[100px] opacity-12 bg-blue-500 pointer-events-none" />
        <div className="absolute -top-10 left-1/4 w-[200px] h-[100px] rounded-full blur-[60px] opacity-8 bg-yellow-500 pointer-events-none" />

        <div className={cn(glass, 'relative p-0 overflow-hidden')}>
          {/* Top accent bar */}
          <div className="h-1 bg-gradient-to-r from-transparent via-blue-500/40 to-transparent" />

          <div className="p-6">
            <div className="flex items-start justify-between gap-4">
              {/* Team identity */}
              <div className="flex items-center gap-4 min-w-0">
                {/* Team logo — larger, more dramatic */}
                <div className="relative">
                  <div className="w-16 h-16 md:w-20 md:h-20 rounded-2xl overflow-hidden border-2 border-zinc-700/50 bg-zinc-800/60 shrink-0 shadow-[0_0_30px_rgba(59,130,246,0.08)]">
                    {teamDetails?.logo || teamDetails?.logoUrl ? (
                      <img
                        src={teamDetails.logo || teamDetails.logoUrl}
                        alt={teamName}
                        className="w-full h-full object-cover"
                        referrerPolicy="no-referrer"
                      />
                    ) : (
                      <div className="w-full h-full flex items-center justify-center bg-gradient-to-br from-zinc-800 to-zinc-900">
                        <Shield className="w-8 h-8 text-zinc-600" />
                      </div>
                    )}
                  </div>
                  {/* Active dot */}
                  <div className="absolute -bottom-1 -right-1 w-4 h-4 rounded-full bg-zinc-900 flex items-center justify-center">
                    <div className="w-2.5 h-2.5 rounded-full bg-emerald-400" />
                  </div>
                </div>

                <div className="min-w-0">
                  <h3 className="text-2xl md:text-3xl font-black text-white italic uppercase tracking-tighter truncate leading-none">
                    {teamName}
                  </h3>
                  <div className="flex items-center gap-2 mt-2">
                    <span className="text-[10px] text-zinc-400 font-bold uppercase tracking-wider">
                      {t('player.coached_by')} {teamDetails?.coachName || t('player.not_available')}
                    </span>
                  </div>
                  {(player.divisionName || player.division) && (
                    <span className="inline-block mt-1.5 text-[10px] text-blue-400 font-bold uppercase tracking-wider bg-blue-500/8 border border-blue-500/15 px-2.5 py-1 rounded-lg">
                      {player.divisionName || player.division}
                    </span>
                  )}
                </div>
              </div>

              {/* Status column */}
              <div className="flex flex-col items-end gap-2 shrink-0">
                <span className="flex items-center gap-1.5 text-[9px] font-black uppercase tracking-wider text-emerald-400">
                  <CheckCircle className="w-3.5 h-3.5" />
                  {t('player.active_member')}
                </span>
                <span className="flex items-center gap-1 text-[9px] font-bold uppercase tracking-wider text-zinc-600">
                  {teamDetails?.rosterLocked
                    ? <><Lock className="w-3 h-3" /> {t('player.roster_locked')}</>
                    : <><Unlock className="w-3 h-3" /> {t('player.roster_open')}</>
                  }
                </span>
              </div>
            </div>

            {/* Team stats row */}
            <div className="grid grid-cols-3 gap-3 mt-5 pt-5 border-t border-zinc-800/60">
              <div className="text-center">
                <p className="text-lg font-black text-white tabular-nums">
                  {teamDetails?.roster?.length || 0}
                </p>
                <p className="text-[9px] font-bold text-zinc-600 uppercase tracking-wider mt-0.5">
                  {t('player.players_count')}
                </p>
              </div>
              {teamDetails?.wins !== undefined ? (
                <div className="text-center border-x border-zinc-800/40">
                  <p className="text-lg font-black text-white tabular-nums">
                    {teamDetails.wins}<span className="text-zinc-600">-</span>{teamDetails.losses}
                  </p>
                  <p className="text-[9px] font-bold text-zinc-600 uppercase tracking-wider mt-0.5">W-L</p>
                </div>
              ) : (
                <div className="text-center border-x border-zinc-800/40">
                  <p className="text-lg font-black text-white tabular-nums">{registrations.length}</p>
                  <p className="text-[9px] font-bold text-zinc-600 uppercase tracking-wider mt-0.5">
                    {t('player.events_count')}
                  </p>
                </div>
              )}
              <div className="text-center">
                {(teamDetails?.city || teamDetails?.provinceState) ? (
                  <>
                    <div className="flex items-center justify-center gap-1">
                      <MapPin className="w-3 h-3 text-zinc-600" />
                      <p className="text-xs font-bold text-white truncate">
                        {teamDetails.city || teamDetails.provinceState}
                      </p>
                    </div>
                    <p className="text-[9px] font-bold text-zinc-600 uppercase tracking-wider mt-0.5">
                      {teamDetails.provinceState && teamDetails.city ? teamDetails.provinceState : 'Location'}
                    </p>
                  </>
                ) : (
                  <>
                    <p className="text-lg font-black text-white tabular-nums">{registrations.length}</p>
                    <p className="text-[9px] font-bold text-zinc-600 uppercase tracking-wider mt-0.5">
                      {t('player.events_count')}
                    </p>
                  </>
                )}
              </div>
            </div>
          </div>
        </div>
      </motion.section>

      {/* ═══════════════════════════════════════════════════════════════════════
          2. EVENTS (merged from EventsTab)
          ═══════════════════════════════════════════════════════════════════════ */}
      <EventsSection registrations={registrations} hasTeam={true} />

      {/* ═══════════════════════════════════════════════════════════════════════
          3. ROSTER — Visual player cards
          ═══════════════════════════════════════════════════════════════════════ */}
      <motion.section {...sectionIn(3)}>
        <div className={cn(glass, 'p-5')}>
          {/* Roster header */}
          <div className="flex items-center justify-between mb-4">
            <div className="flex items-center gap-2.5">
              <div className="w-7 h-7 rounded-lg bg-blue-500/10 flex items-center justify-center">
                <Users className="w-3.5 h-3.5 text-blue-400" />
              </div>
              <h3 className="text-sm font-black uppercase italic tracking-tighter text-white">
                {t('player.your_squad')}
              </h3>
            </div>
            <span className="text-[10px] font-bold text-zinc-600 uppercase tracking-wide tabular-nums">
              {filteredRoster.length} {filteredRoster.length === 1 ? 'player' : t('player.players_count')}
            </span>
          </div>

          {/* Division toggle */}
          {allDivisions.length > 1 && (
            <div className="flex flex-wrap gap-1.5 mb-4">
              {allDivisions.map((div) => (
                <button
                  key={div}
                  onClick={() => setSelectedDiv(selectedDiv === div ? '' : div)}
                  className={cn(
                    'px-3.5 py-1.5 rounded-lg text-[10px] font-black uppercase tracking-wider border backdrop-blur-sm transition-all',
                    selectedDiv === div
                      ? 'bg-yellow-500/15 border-yellow-500/30 text-yellow-500 shadow-[0_0_12px_rgba(234,179,8,0.08)]'
                      : 'bg-zinc-800/40 border-zinc-700/40 text-zinc-500 hover:border-zinc-600 hover:text-zinc-300'
                  )}
                >
                  {div}
                </button>
              ))}
              {selectedDiv && (
                <button
                  onClick={() => setSelectedDiv('')}
                  className="px-3 py-1.5 rounded-lg text-[10px] font-bold text-zinc-600 hover:text-zinc-400 transition-colors"
                >
                  Show All
                </button>
              )}
            </div>
          )}

          {/* Roster grid — visual cards */}
          {filteredRoster.length > 0 ? (
            <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
              {filteredRoster.map((rosterPlayer: Player, index: number) => {
                const isPlayerVerified = rosterPlayer.isVerified === 1;
                const playerName = rosterPlayer.name || [rosterPlayer.firstName, rosterPlayer.lastName].filter(Boolean).join(' ');
                const initials = [rosterPlayer.firstName, rosterPlayer.lastName]
                  .filter(Boolean)
                  .map(n => (n as string)[0])
                  .join('');

                return (
                  <motion.div
                    key={rosterPlayer.id}
                    initial={{ opacity: 0, y: 12 }}
                    animate={{ opacity: 1, y: 0 }}
                    transition={{ delay: 0.05 + index * 0.03, duration: 0.35 }}
                  >
                    <div className={cn(
                      'relative p-4 rounded-xl border transition-all duration-200',
                      'bg-zinc-900/50 hover:bg-zinc-800/40 group',
                      isPlayerVerified ? 'border-zinc-800/50' : 'border-zinc-800/30'
                    )}>
                      <div className="flex items-center gap-3">
                        {/* Avatar */}
                        <div className={cn(
                          'w-10 h-10 rounded-xl flex items-center justify-center shrink-0 text-xs font-black uppercase',
                          isPlayerVerified
                            ? 'bg-gradient-to-br from-emerald-500/15 to-emerald-600/5 text-emerald-400 border border-emerald-500/15'
                            : 'bg-zinc-800/60 text-zinc-500 border border-zinc-700/30'
                        )}>
                          {initials || '?'}
                        </div>

                        {/* Info */}
                        <div className="min-w-0 flex-1">
                          <p className="text-sm font-bold text-white truncate">{playerName}</p>
                          <div className="flex items-center gap-2 mt-0.5">
                            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">
                              {rosterPlayer.position || 'N/A'}
                              {rosterPlayer.number ? ` · #${rosterPlayer.number}` : ''}
                            </p>
                            {!selectedDiv && (rosterPlayer.divisionName || rosterPlayer.division) && (
                              <span className="text-[9px] font-bold text-blue-400 bg-blue-500/8 border border-blue-500/15 px-1.5 py-0.5 rounded-md">
                                {rosterPlayer.divisionName || rosterPlayer.division}
                              </span>
                            )}
                          </div>
                        </div>

                        {/* Verification indicator */}
                        <div className={cn(
                          'w-2 h-2 rounded-full shrink-0',
                          isPlayerVerified ? 'bg-emerald-400 shadow-[0_0_8px_rgba(52,211,153,0.3)]' : 'bg-zinc-700'
                        )} />
                      </div>

                      {/* Subtle bottom accent */}
                      {isPlayerVerified && (
                        <div className="absolute bottom-0 left-4 right-4 h-px bg-gradient-to-r from-transparent via-emerald-500/15 to-transparent" />
                      )}
                    </div>
                  </motion.div>
                );
              })}
            </div>
          ) : teamDetails?.roster?.length ? (
            <p className="text-sm text-zinc-500 italic py-4 text-center">
              No players in this division yet.
            </p>
          ) : (
            <p className="text-sm text-zinc-500 italic py-4 text-center">
              {t('player.roster_not_available')}
            </p>
          )}
        </div>
      </motion.section>
    </div>
  );
}
