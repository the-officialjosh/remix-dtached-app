import React, { useState } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import type { Player, Team, TeamJoinRequest, EventRegistration } from '../../types';
import {
  Users, AlertTriangle, CheckCircle, Lock, Unlock, Calendar,
  MapPin, Trophy, ChevronRight, Shield, UserPlus,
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
// FREE AGENT VIEW — No team, show invite code join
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
      {/* Header */}
      <motion.div {...sectionIn(0)} className="flex items-center gap-3">
        <div className="w-10 h-10 rounded-xl bg-blue-500/10 border border-blue-500/20 flex items-center justify-center">
          <UserPlus className="w-5 h-5 text-blue-400" />
        </div>
        <div>
          <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">
            {t('player.join_team')}
          </h3>
          <p className="text-[10px] text-zinc-500 font-medium">{t('player.not_on_team')}</p>
        </div>
      </motion.div>

      {/* Invite Code Card */}
      <motion.section {...sectionIn(1)}>
        <div className={cn(glass, 'p-6 space-y-5')}>
          <div className="flex items-center gap-3">
            <div className="w-9 h-9 rounded-xl bg-yellow-500/10 border border-yellow-500/20 flex items-center justify-center">
              <Lock className="w-4 h-4 text-yellow-500" />
            </div>
            <div>
              <p className="text-xs font-black text-zinc-300 uppercase tracking-widest">
                {t('player.invite_code')}
              </p>
              <p className="text-[10px] text-zinc-500 mt-0.5">
                Enter the invite code your coach shared to join a team.
              </p>
            </div>
          </div>

          <div className="flex gap-3">
            <input
              placeholder={t('player.enter_invite')}
              value={inviteCode}
              onChange={e => setInviteCode(e.target.value)}
              onKeyDown={e => e.key === 'Enter' && handleJoin()}
              className="flex-1 bg-zinc-900/60 border-2 border-zinc-700/60 px-5 py-3.5 rounded-xl text-base text-white font-mono uppercase tracking-[0.2em] placeholder:text-zinc-600 focus:outline-none focus:border-yellow-500/50 transition-colors"
            />
            <button
              onClick={handleJoin}
              disabled={joining || !inviteCode.trim()}
              className={cn(
                'px-6 py-3.5 font-black text-xs uppercase rounded-xl transition-all',
                'bg-yellow-500 text-black hover:bg-yellow-400 disabled:opacity-50',
                'shadow-[0_0_20px_rgba(234,179,8,0.15)]'
              )}
            >
              {joining ? t('player.joining') : t('player.join_team_btn')}
            </button>
          </div>

          <AnimatePresence>
            {joinMsg && (
              <motion.div
                initial={{ opacity: 0, y: 8 }}
                animate={{ opacity: 1, y: 0 }}
                exit={{ opacity: 0 }}
                className="p-3 bg-green-500/10 border border-green-500/20 rounded-xl text-sm text-green-400 font-bold"
              >
                {joinMsg}
              </motion.div>
            )}
            {joinError && (
              <motion.div
                initial={{ opacity: 0, y: 8 }}
                animate={{ opacity: 1, y: 0 }}
                exit={{ opacity: 0 }}
                className="flex items-center gap-2 p-3 bg-red-500/10 border border-red-500/20 rounded-xl text-sm text-red-400"
              >
                <AlertTriangle className="w-4 h-4 shrink-0" /> {joinError}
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

      {/* Events for free agent — likely empty */}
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
          <div className="flex items-center gap-2">
            <Calendar className="w-4 h-4 text-yellow-500" />
            <h3 className="text-sm font-black uppercase italic tracking-tighter text-white">
              {t('player.my_events') || 'My Events'}
            </h3>
          </div>
          <span className="text-[10px] font-bold text-zinc-600 uppercase tracking-wide">
            {registrations.length} {registrations.length === 1 ? 'event' : 'events'}
          </span>
        </div>

        {registrations.length === 0 ? (
          <div className="flex flex-col items-center justify-center py-8 gap-3">
            <div className="w-12 h-12 rounded-2xl bg-zinc-800/60 border border-zinc-700/30 flex items-center justify-center">
              <Calendar className="w-5 h-5 text-zinc-700" />
            </div>
            <p className="text-sm text-zinc-600 font-bold">
              {t('player.no_events') || 'No events yet'}
            </p>
            <p className="text-[10px] text-zinc-700 max-w-[260px] text-center">
              {hasTeam
                ? 'Your coach will register the team for upcoming events.'
                : 'Join a team to participate in events and tournaments.'}
            </p>
          </div>
        ) : (
          <div className="space-y-2">
            {registrations.map((reg: EventRegistration, index: number) => {
              const isConfirmed = reg.status === 'CONFIRMED' || reg.paymentStatus === 'PAID';

              return (
                <motion.div
                  key={reg.id}
                  initial={{ opacity: 0, x: -12 }}
                  animate={{ opacity: 1, x: 0 }}
                  transition={{ delay: 0.1 + index * 0.05, duration: 0.3 }}
                  className={cn(
                    glass,
                    'p-4 border-l-[3px] hover:bg-zinc-800/30 transition-colors',
                    isConfirmed ? 'border-l-emerald-500' : hasTeam ? 'border-l-amber-500' : 'border-l-yellow-500'
                  )}
                >
                  <div className="flex items-start justify-between gap-3">
                    <div className="min-w-0">
                      <p className="text-sm font-bold text-white truncate">
                        {reg.eventName || 'Event'}
                      </p>
                      <div className="flex items-center gap-2 mt-1">
                        <span className="text-[10px] text-zinc-500 font-bold">
                          {reg.divisionName || 'Open'}
                        </span>
                        {reg.teamName && (
                          <>
                            <span className="text-zinc-700">&middot;</span>
                            <span className="text-[10px] text-zinc-500 font-bold">{reg.teamName}</span>
                          </>
                        )}
                      </div>
                    </div>

                    {/* Status badge */}
                    <span className={cn(
                      'flex items-center gap-1 text-[9px] font-black uppercase tracking-wider px-2 py-1 rounded-lg border shrink-0',
                      isConfirmed
                        ? 'text-emerald-400 bg-emerald-500/10 border-emerald-500/20'
                        : !hasTeam
                          ? 'text-yellow-500 bg-yellow-500/10 border-yellow-500/20'
                          : 'text-amber-400 bg-amber-500/10 border-amber-500/20'
                    )}>
                      <span className={cn(
                        'w-1.5 h-1.5 rounded-full',
                        isConfirmed ? 'bg-emerald-400' : !hasTeam ? 'bg-yellow-500' : 'bg-amber-400'
                      )} />
                      {isConfirmed ? 'Confirmed' : !hasTeam ? 'Join Team' : 'Pending'}
                    </span>
                  </div>

                  {/* Status message */}
                  {!isConfirmed && (
                    <p className="text-[10px] text-zinc-600 mt-2">
                      {!hasTeam
                        ? 'Join a team to participate in this event.'
                        : 'Your team must complete payment to confirm your spot.'}
                    </p>
                  )}
                  {isConfirmed && (
                    <p className="text-[10px] text-emerald-500/60 mt-2 font-bold">
                      You're in — your team has confirmed your spot.
                    </p>
                  )}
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
          1. TEAM HERO
          ═══════════════════════════════════════════════════════════════════════ */}
      <motion.section {...sectionIn(0)} className="relative overflow-hidden">
        {/* Ambient team glow */}
        <div className="absolute -top-16 left-1/2 -translate-x-1/2 w-[350px] h-[150px] rounded-full blur-[80px] opacity-15 bg-blue-500 pointer-events-none" />

        <div className={cn(glass, 'relative p-6')}>
          <div className="flex items-start justify-between gap-4">
            {/* Team identity */}
            <div className="flex items-center gap-4 min-w-0">
              {/* Team logo */}
              <div className="w-14 h-14 rounded-xl overflow-hidden border-2 border-zinc-700/50 bg-zinc-800/50 shrink-0">
                {teamDetails?.logo || teamDetails?.logoUrl ? (
                  <img
                    src={teamDetails.logo || teamDetails.logoUrl}
                    alt={teamName}
                    className="w-full h-full object-cover"
                    referrerPolicy="no-referrer"
                  />
                ) : (
                  <div className="w-full h-full flex items-center justify-center">
                    <Shield className="w-6 h-6 text-zinc-600" />
                  </div>
                )}
              </div>

              <div className="min-w-0">
                <h3 className="text-xl font-black text-white italic uppercase tracking-tighter truncate">
                  {teamName}
                </h3>
                <div className="flex items-center gap-2 mt-1">
                  <span className="text-[10px] text-zinc-500 font-bold">
                    Coach: {teamDetails?.coachName || t('player.not_available')}
                  </span>
                  {(player.divisionName || player.division) && (
                    <>
                      <span className="text-zinc-700">&middot;</span>
                      <span className="text-[10px] text-blue-400 font-bold">
                        {player.divisionName || player.division}
                      </span>
                    </>
                  )}
                </div>
              </div>
            </div>

            {/* Status badges */}
            <div className="flex flex-col items-end gap-1.5 shrink-0">
              <span className="flex items-center gap-1 text-[9px] font-black uppercase tracking-wider text-emerald-400">
                <span className="w-1.5 h-1.5 rounded-full bg-emerald-400" />
                <CheckCircle className="w-3 h-3" />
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

          {/* Quick team stats */}
          <div className="flex flex-wrap gap-2 mt-4 pt-4 border-t border-zinc-800/60">
            <div className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-zinc-800/60 border border-zinc-700/30">
              <Users className="w-3 h-3 text-zinc-500" />
              <span className="text-[10px] text-zinc-400 font-bold">
                Roster: <span className="text-white">{teamDetails?.roster?.length || 0}</span>
              </span>
            </div>
            {teamDetails?.wins !== undefined && (
              <div className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-zinc-800/60 border border-zinc-700/30">
                <Trophy className="w-3 h-3 text-yellow-500" />
                <span className="text-[10px] text-zinc-400 font-bold">
                  Record: <span className="text-white">{teamDetails.wins}W-{teamDetails.losses}L</span>
                </span>
              </div>
            )}
            {(teamDetails?.city || teamDetails?.provinceState) && (
              <div className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-zinc-800/60 border border-zinc-700/30">
                <MapPin className="w-3 h-3 text-zinc-500" />
                <span className="text-[10px] text-zinc-400 font-bold">
                  {[teamDetails.city, teamDetails.provinceState].filter(Boolean).join(', ')}
                </span>
              </div>
            )}
            <div className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-zinc-800/60 border border-zinc-700/30">
              <Calendar className="w-3 h-3 text-zinc-500" />
              <span className="text-[10px] text-zinc-400 font-bold">
                Events: <span className="text-white">{registrations.length}</span>
              </span>
            </div>
          </div>
        </div>
      </motion.section>

      {/* ═══════════════════════════════════════════════════════════════════════
          2. EVENTS (merged from EventsTab)
          ═══════════════════════════════════════════════════════════════════════ */}
      <EventsSection registrations={registrations} hasTeam={true} />

      {/* ═══════════════════════════════════════════════════════════════════════
          3. ROSTER
          ═══════════════════════════════════════════════════════════════════════ */}
      <motion.section {...sectionIn(3)}>
        <div className={cn(glass, 'p-5')}>
          {/* Roster header */}
          <div className="flex items-center justify-between mb-4">
            <div className="flex items-center gap-2">
              <Users className="w-4 h-4 text-blue-400" />
              <h3 className="text-sm font-black uppercase italic tracking-tighter text-white">
                {t('player.current_roster') || 'Roster'}
              </h3>
            </div>
            <span className="text-[10px] font-bold text-zinc-600 uppercase tracking-wide">
              {filteredRoster.length} {filteredRoster.length === 1 ? 'player' : 'players'}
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

          {/* Roster grid */}
          {filteredRoster.length > 0 ? (
            <div className="grid grid-cols-1 md:grid-cols-2 gap-2">
              {filteredRoster.map((rosterPlayer: Player, index: number) => {
                const isPlayerVerified = rosterPlayer.isVerified === 1;
                return (
                  <motion.div
                    key={rosterPlayer.id}
                    initial={{ opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    transition={{ delay: 0.05 + index * 0.025, duration: 0.3 }}
                  >
                    <div className={cn(
                      glass,
                      'px-4 py-3 flex items-center justify-between gap-3 border-l-[3px] hover:bg-zinc-800/30 transition-colors',
                      isPlayerVerified ? 'border-l-emerald-500' : 'border-l-zinc-700'
                    )}>
                      <div className="min-w-0">
                        <p className="text-sm font-bold text-white truncate">
                          {rosterPlayer.name || [rosterPlayer.firstName, rosterPlayer.lastName].filter(Boolean).join(' ')}
                        </p>
                        <div className="flex items-center gap-2 mt-0.5">
                          <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">
                            {rosterPlayer.position || 'N/A'}
                            {rosterPlayer.number ? ` · #${rosterPlayer.number}` : ''}
                          </p>
                          {!selectedDiv && (rosterPlayer.divisionName || rosterPlayer.division) && (
                            <span className="text-[9px] font-bold text-blue-400 bg-blue-500/10 border border-blue-500/20 px-1.5 py-0.5 rounded-full">
                              {rosterPlayer.divisionName || rosterPlayer.division}
                            </span>
                          )}
                        </div>
                      </div>
                      <span className={cn(
                        'flex items-center gap-1 text-[9px] font-bold uppercase px-2 py-1 rounded-lg border shrink-0',
                        isPlayerVerified
                          ? 'bg-emerald-500/10 border-emerald-500/20 text-emerald-400'
                          : 'bg-zinc-800/60 border-zinc-700/40 text-zinc-500'
                      )}>
                        <span className={cn(
                          'w-1.5 h-1.5 rounded-full',
                          isPlayerVerified ? 'bg-emerald-400' : 'bg-zinc-600'
                        )} />
                        {isPlayerVerified ? t('common.verified') : t('player.pending_card')}
                      </span>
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
