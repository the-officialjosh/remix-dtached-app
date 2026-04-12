import React, { useState } from 'react';
import { motion } from 'motion/react';
import type { Player, Team, TeamJoinRequest } from '../../types';
import { Users, AlertTriangle, CheckCircle, Lock, Unlock } from 'lucide-react';
import { useLanguage } from '../../lib/LanguageContext';
import { useAuth } from '../../lib/AuthContext';
import { API_URL as API } from '../../lib/api';

export interface PlayerTeamTabProps {
  player: Player;
  teamDetails: Team | null;
  teamRequests: TeamJoinRequest[];
}

export default function PlayerTeamTab({ player, teamDetails, teamRequests }: PlayerTeamTabProps) {
  const { t } = useLanguage();
  const teamName = player.teamName;
  const { token } = useAuth();
  const [inviteCode, setInviteCode] = useState('');
  const [joining, setJoining] = useState(false);
  const [joinMsg, setJoinMsg] = useState('');
  const [joinError, setJoinError] = useState('');

  // Division filtering state
  const playerDivision = player.divisionName || player.division || '';
  const [selectedDiv, setSelectedDiv] = useState<string>(playerDivision);

  // Derive divisions from roster
  const allDivisions = React.useMemo(() => {
    if (!teamDetails?.roster) return [];
    return Array.from(new Set(
      teamDetails.roster.map((rp: Player) => rp.divisionName || rp.division).filter(Boolean)
    )) as string[];
  }, [teamDetails?.roster]);

  // Filter roster by division
  const filteredRoster = React.useMemo(() => {
    if (!teamDetails?.roster) return [];
    if (!selectedDiv) return teamDetails.roster;
    return teamDetails.roster.filter((rp: Player) => (rp.divisionName || rp.division) === selectedDiv);
  }, [teamDetails?.roster, selectedDiv]);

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

  if (!teamName) {
    return (
      <div className="space-y-8">
        {/* Page Header */}
        <motion.div initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} className="flex items-center gap-4">
          <div className="w-11 h-11 rounded-2xl bg-blue-500/10 border border-blue-500/20 flex items-center justify-center">
            <Users className="w-5 h-5 text-blue-400" />
          </div>
          <div>
            <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{t('player.join_team')}</h3>
            <p className="text-xs text-zinc-500">{t('player.not_on_team')}</p>
          </div>
        </motion.div>

        {/* Invite Code Card */}
        <motion.div initial={{ opacity: 0, y: 16 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.06 }}>
          <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-5">
            <div className="flex items-center gap-3">
              <div className="w-9 h-9 rounded-xl bg-yellow-500/10 border border-yellow-500/20 flex items-center justify-center">
                <Lock className="w-4 h-4 text-yellow-500" />
              </div>
              <div>
                <p className="text-xs font-black text-zinc-300 uppercase tracking-widest">{t('player.invite_code')}</p>
                <p className="text-[10px] text-zinc-500 mt-0.5">Enter the invite code your coach shared to join a team as a player.</p>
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
                className="px-6 py-3.5 bg-yellow-500 text-black font-black text-xs uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50 shadow-[0_0_20px_rgba(234,179,8,0.15)]"
              >
                {joining ? t('player.joining') : t('player.join_team_btn')}
              </button>
            </div>

            {joinMsg && (
              <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} className="p-3 bg-green-500/10 border border-green-500/20 rounded-xl text-sm text-green-400 font-bold">
                {joinMsg}
              </motion.div>
            )}
            {joinError && (
              <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} className="flex items-center gap-2 p-3 bg-red-500/10 border border-red-500/20 rounded-xl text-sm text-red-400">
                <AlertTriangle className="w-4 h-4 shrink-0" /> {joinError}
              </motion.div>
            )}
          </div>
        </motion.div>

        {teamRequests.length > 0 && (
          <motion.div initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.12 }}>
            <div className="p-4 rounded-2xl bg-blue-500/5 backdrop-blur-sm border border-blue-500/20 text-sm text-blue-400">
              {t('player.pending_requests_check').replace(/^/, `${teamRequests.length} `)}
            </div>
          </motion.div>
        )}
      </div>
    );
  }

  return (
    <div className="space-y-8">
      {/* Page Header */}
      <motion.div initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} className="flex items-center gap-4">
        <div className="w-11 h-11 rounded-2xl bg-blue-500/10 border border-blue-500/20 flex items-center justify-center">
          <Users className="w-5 h-5 text-blue-400" />
        </div>
        <div>
          <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{t('player.team_roster')}</h3>
          <p className="text-xs text-zinc-500">{teamName}</p>
        </div>
      </motion.div>

      {/* Team Info Hero Card */}
      <motion.div initial={{ opacity: 0, y: 16 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.06 }}>
        <div className="p-6 rounded-2xl bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 space-y-5">
          <div className="flex justify-between items-center pb-4 border-b border-zinc-800/60">
            <div>
              <p className="text-2xl font-black text-white italic">{teamName}</p>
              <p className="text-xs text-zinc-500 mt-0.5">{t('player.coach')}: {teamDetails?.coachName || t('player.not_available')}</p>
            </div>
            <div className="text-right space-y-1.5">
              <div className="flex items-center justify-end gap-1.5 text-green-400 text-xs font-bold uppercase">
                <span className="w-1.5 h-1.5 rounded-full bg-green-400" />
                <CheckCircle className="w-3 h-3" /> {t('player.active_member')}
              </div>
              <div className="flex items-center justify-end gap-1.5 text-zinc-500 text-[10px] font-bold uppercase">
                {(teamDetails?.rosterLocked) ? <Lock className="w-3 h-3" /> : <Unlock className="w-3 h-3" />}
                {(teamDetails?.rosterLocked) ? t('player.roster_locked') : t('player.roster_open')}
              </div>
            </div>
          </div>

          {filteredRoster.length > 0 ? (
            <div className="space-y-4">
              <div className="flex items-center justify-between">
                <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('player.current_roster')}</p>
                <p className="text-[10px] text-zinc-600">{filteredRoster.length} {filteredRoster.length === 1 ? 'player' : 'players'}</p>
              </div>

              {/* Division toggle */}
              {allDivisions.length > 1 && (
                <div className="flex flex-wrap gap-1.5">
                  {allDivisions.map((div) => (
                    <button
                      key={div}
                      onClick={() => setSelectedDiv(selectedDiv === div ? '' : div)}
                      className={`px-3.5 py-1.5 rounded-lg text-[10px] font-black uppercase tracking-wider border backdrop-blur-sm transition-all ${
                        selectedDiv === div
                          ? 'bg-yellow-500/15 border-yellow-500/30 text-yellow-500 shadow-[0_0_12px_rgba(234,179,8,0.08)]'
                          : 'bg-zinc-800/40 border-zinc-700/40 text-zinc-500 hover:border-zinc-600 hover:text-zinc-300'
                      }`}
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

              <div className="grid grid-cols-1 md:grid-cols-2 gap-2.5">
                {filteredRoster.map((rosterPlayer: Player, index: number) => {
                  const isPlayerVerified = rosterPlayer.isVerified === 1;
                  return (
                    <motion.div
                      key={rosterPlayer.id}
                      initial={{ opacity: 0, y: 10 }}
                      animate={{ opacity: 1, y: 0 }}
                      transition={{ delay: index * 0.03 }}
                    >
                      <div className={`bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-xl px-4 py-3.5 flex items-center justify-between gap-3 border-l-[3px] hover:shadow-lg hover:shadow-zinc-900/40 transition-shadow ${
                        isPlayerVerified ? 'border-l-green-500' : 'border-l-zinc-600'
                      }`}>
                        <div>
                          <p className="text-sm font-bold text-white">
                            {rosterPlayer.name || [rosterPlayer.firstName, rosterPlayer.lastName].filter(Boolean).join(' ')}
                          </p>
                          <div className="flex items-center gap-2">
                            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">
                              {rosterPlayer.position || 'N/A'} {rosterPlayer.number ? `• #${rosterPlayer.number}` : ''}
                            </p>
                            {!selectedDiv && (rosterPlayer.divisionName || rosterPlayer.division) && (
                              <span className="text-[9px] font-bold text-blue-400 bg-blue-500/10 border border-blue-500/20 px-1.5 py-0.5 rounded-full">
                                {rosterPlayer.divisionName || rosterPlayer.division}
                              </span>
                            )}
                          </div>
                        </div>
                        <span className={`flex items-center gap-1.5 text-[10px] font-bold uppercase px-2.5 py-1 rounded-lg border ${
                          isPlayerVerified
                            ? 'bg-green-500/10 border-green-500/20 text-green-400'
                            : 'bg-zinc-800/60 border-zinc-700/40 text-zinc-500'
                        }`}>
                          <span className={`w-1.5 h-1.5 rounded-full ${isPlayerVerified ? 'bg-green-400' : 'bg-zinc-600'}`} />
                          {isPlayerVerified ? t('common.verified') : t('player.pending_card')}
                        </span>
                      </div>
                    </motion.div>
                  );
                })}
              </div>
            </div>
          ) : teamDetails?.roster?.length ? (
            <p className="text-sm text-zinc-400 italic">
              No players in this division yet.
            </p>
          ) : (
            <p className="text-sm text-zinc-400 italic">
              {t('player.roster_not_available')}
            </p>
          )}
        </div>
      </motion.div>
    </div>
  );
}
