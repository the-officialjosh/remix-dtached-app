import React, { useState } from 'react';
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
      <div className="space-y-6">
        <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{t('player.join_team')}</h3>
        <p className="text-sm text-zinc-400">{t('player.not_on_team')}</p>

        {/* Option 1: Player Invite Code */}
        <div className="bg-zinc-800/50 border border-zinc-800 rounded-2xl p-6 space-y-4">
          <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('player.invite_code')}</p>
          <p className="text-xs text-zinc-400">Enter the invite code your coach shared to join a team as a player.</p>
          <div className="flex gap-3">
            <input
              placeholder={t('player.enter_invite')}
              value={inviteCode}
              onChange={e => setInviteCode(e.target.value)}
              onKeyDown={e => e.key === 'Enter' && handleJoin()}
              className="flex-1 bg-zinc-900 border border-zinc-700 px-4 py-3 rounded-xl text-sm text-white font-mono uppercase tracking-widest placeholder:text-zinc-600 focus:outline-none focus:border-yellow-500/50"
            />
            <button
              onClick={handleJoin}
              disabled={joining || !inviteCode.trim()}
              className="px-6 py-3 bg-yellow-500 text-black font-black text-xs uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50"
            >
              {joining ? t('player.joining') : t('player.join_team_btn')}
            </button>
          </div>

          {joinMsg && (
            <div className="p-3 bg-green-500/10 border border-green-500/20 rounded-xl text-sm text-green-400 font-bold">
              {joinMsg}
            </div>
          )}
          {joinError && (
            <div className="flex items-center gap-2 p-3 bg-red-500/10 border border-red-500/20 rounded-xl text-sm text-red-400">
              <AlertTriangle className="w-4 h-4 shrink-0" /> {joinError}
            </div>
          )}
        </div>

        {teamRequests.length > 0 && (
          <div className="p-4 rounded-xl border border-blue-500/20 bg-blue-500/5 text-sm text-blue-400">
            {t('player.pending_requests_check').replace(/^/, `${teamRequests.length} `)}
          </div>
        )}
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{t('player.team_roster')}</h3>

      <div className="p-5 rounded-2xl shadow-inner bg-zinc-800/20 border border-zinc-800 space-y-4">
        <div className="flex justify-between items-center pb-4 border-b border-zinc-800">
          <div>
            <p className="text-2xl font-black text-white italic">{teamName}</p>
            <p className="text-xs text-zinc-500">{t('player.coach')}: {teamDetails?.coachName || t('player.not_available')}</p>
          </div>
          <div className="text-right">
            <div className="flex items-center justify-end gap-1 text-green-400 text-xs font-bold uppercase mb-1">
              <CheckCircle className="w-3 h-3" /> {t('player.active_member')}
            </div>
            <div className="flex items-center justify-end gap-1 text-zinc-500 text-[10px] font-bold uppercase">
              {(teamDetails?.rosterLocked) ? <Lock className="w-3 h-3" /> : <Unlock className="w-3 h-3" />}
              {(teamDetails?.rosterLocked) ? t('player.roster_locked') : t('player.roster_open')}
            </div>
          </div>
        </div>

        {filteredRoster.length > 0 ? (
          <div className="space-y-3">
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
                    className={`px-3 py-1.5 rounded-lg text-[10px] font-black uppercase tracking-wider border transition-all ${
                      selectedDiv === div
                        ? 'bg-yellow-500/15 border-yellow-500/30 text-yellow-500'
                        : 'bg-zinc-800/50 border-zinc-700/50 text-zinc-500 hover:border-zinc-600 hover:text-zinc-300'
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

            <div className="grid grid-cols-1 md:grid-cols-2 gap-2">
              {filteredRoster.map((rosterPlayer: Player) => (
                <div key={rosterPlayer.id} className="bg-zinc-900 border border-zinc-800 rounded-xl px-4 py-3 flex items-center justify-between gap-3">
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
                  <span className={`text-[10px] font-bold uppercase px-2 py-1 rounded ${
                    rosterPlayer.isVerified === 1 || rosterPlayer.isVerified === 1
                      ? 'bg-green-500/10 text-green-400'
                      : 'bg-zinc-800 text-zinc-500'
                  }`}>
                    {rosterPlayer.isVerified === 1 || rosterPlayer.isVerified === 1 ? t('common.verified') : t('player.pending_card')}
                  </span>
                </div>
              ))}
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
    </div>
  );
}
