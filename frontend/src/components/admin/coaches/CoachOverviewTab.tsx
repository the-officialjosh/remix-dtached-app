import {
  Users, UserPlus, UserCog, Lock, Unlock, CalendarCheck,
  Check, Clock, ChevronRight, AlertTriangle, Ticket, Search, Edit3,
} from 'lucide-react';
import { StatCard } from './CoachViewComponents';
import { InfoRow } from './CoachViewComponents';
import { formatStaffRole } from '../../../lib/utils';
import { useLanguage } from '../../../lib/LanguageContext';
import type { Player, TeamStaffMember, RegistrationView, Team, TeamJoinRequest, TournamentEvent } from '../../../types';

type Tab = 'overview' | 'profile' | 'invite' | 'roster' | 'requests' | 'events' | 'freeagents' | 'staff' | 'settings';

export interface CoachOverviewTabProps {
  team: Team;
  teamTag: string;
  rosterCount: number;
  isLocked: boolean;
  teamStatus: string;
  pendingJoins: TeamJoinRequest[];
  staffList: TeamStaffMember[];
  myRegistrations: RegistrationView[];
  events: TournamentEvent[];
  setTab: (tab: Tab) => void;
}

export function CoachOverviewTab({
  team,
  teamTag,
  rosterCount,
  isLocked,
  teamStatus,
  pendingJoins,
  staffList,
  myRegistrations,
  events,
  setTab,
}: CoachOverviewTabProps) {
  const { t } = useLanguage();
  return (
    <div className="space-y-8">
      <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{t('admin.coach_view.team_overview')}</h3>

      {/* Stat Cards */}
      <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-3">
        <StatCard label="Roster" value={rosterCount} icon={Users} color="text-blue-400" />
        <StatCard label="Pending" value={pendingJoins.length} icon={UserPlus} color="text-yellow-500" />
        <StatCard label="Staff" value={staffList.length} icon={UserCog} color="text-purple-400" />
        <StatCard
          label="Roster"
          value={isLocked ? 'Locked' : 'Open'}
          icon={isLocked ? Lock : Unlock}
          color={isLocked ? 'text-red-400' : 'text-green-400'}
        />
        <StatCard label="Events" value={myRegistrations.length} icon={CalendarCheck} color="text-cyan-400" />
        <StatCard
          label="Status"
          value={teamStatus}
          icon={teamStatus === 'APPROVED' ? Check : Clock}
          color={teamStatus === 'APPROVED' ? 'text-green-400' : 'text-orange-400'}
        />
      </div>

      {/* Quick Info */}
      <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
        <InfoRow label="Team Tag" value={teamTag} mono />
        <InfoRow label="Division" value={team.division || 'N/A'} />
        <InfoRow label="Location" value={[team.city, team.provinceState].filter(Boolean).join(', ') || 'N/A'} />
      </div>

      {/* Alerts Section */}
      <div className="space-y-3">
        {pendingJoins.length > 0 && (
          <button
            onClick={() => setTab('requests')}
            className="w-full flex items-center justify-between bg-blue-500/5 border border-blue-500/20 px-4 py-3 rounded-xl hover:bg-blue-500/10 transition-all"
          >
            <span className="text-sm text-blue-400 font-bold">
              <UserPlus className="w-4 h-4 inline mr-2" />
              {pendingJoins.length} pending join request{pendingJoins.length !== 1 ? 's' : ''}
            </span>
            <ChevronRight className="w-4 h-4 text-blue-400" />
          </button>
        )}

        {/* Unverified players alert */}
        {(team?.roster || []).filter((p: Player) => !(p.isVerified)).length > 0 && (
          <div className="flex items-center justify-between bg-amber-500/5 border border-amber-500/20 px-4 py-3 rounded-xl">
            <span className="text-sm text-amber-400 font-bold">
              <AlertTriangle className="w-4 h-4 inline mr-2" />
              {(team?.roster || []).filter((p: Player) => !(p.isVerified)).length} player{(team?.roster || []).filter((p: Player) => !(p.isVerified)).length !== 1 ? 's' : ''} awaiting verification
            </span>
          </div>
        )}
      </div>

      {/* Two-Column Layout: Staff + Roster */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
        {/* Team Admins */}
        <div className="space-y-3">
          <div className="flex items-center justify-between">
            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('admin.coach_view.team_staff')}</p>
            <button onClick={() => setTab('staff')} className="text-[9px] text-yellow-500 font-bold uppercase hover:text-yellow-400">{t('admin.coach_view.manage_arrow')}</button>
          </div>
          {staffList.length === 0 ? (
            <p className="text-xs text-zinc-600 italic">{t('admin.coach_view.no_staff_loaded')}</p>
          ) : (
            <div className="space-y-2">
              {staffList.map((s: TeamStaffMember) => (
                <div key={s.id} className="flex items-center justify-between bg-zinc-800/50 px-3 py-2 rounded-xl">
                  <div className="flex items-center gap-2">
                    <div className="w-6 h-6 rounded-full bg-zinc-700 flex items-center justify-center">
                      <span className="text-[8px] text-yellow-500 font-black">
                        {(s.firstName || '?')[0]}{(s.lastName || '?')[0]}
                      </span>
                    </div>
                    <span className="text-xs text-white font-bold">{s.firstName} {s.lastName}</span>
                  </div>
                  <span className="text-[9px] text-zinc-500 font-bold uppercase">{formatStaffRole(s.role)}</span>
                </div>
              ))}
            </div>
          )}
        </div>

        {/* Roster Breakdown */}
        <div className="space-y-3">
          <div className="flex items-center justify-between">
            <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('admin.coach_view.roster_breakdown')}</p>
            <button onClick={() => setTab('roster')} className="text-[9px] text-yellow-500 font-bold uppercase hover:text-yellow-400">{t('admin.coach_view.view_all_arrow')}</button>
          </div>
          {rosterCount === 0 ? (
            <p className="text-xs text-zinc-600 italic">{t('admin.coach_view.no_players_roster')}</p>
          ) : (
            <div className="space-y-1">
              {Object.entries(
                (team?.roster || []).reduce((acc: Record<string, number>, p: Player) => {
                  const pos = p.position || 'Unassigned';
                  acc[pos] = (acc[pos] || 0) + 1;
                  return acc;
                }, {} as Record<string, number>)
              ).sort(([,a], [,b]) => (b as number) - (a as number)).map(([pos, count]) => (
                <div key={pos} className="flex items-center justify-between bg-zinc-800/30 px-3 py-1.5 rounded-lg">
                  <span className="text-xs text-zinc-300">{pos}</span>
                  <span className="text-xs text-white font-bold">{count}</span>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      {/* Upcoming Events */}
      {(events.length > 0 || myRegistrations.length > 0) && (
        <div className="space-y-3">
          <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('admin.coach_view.events_regs')}</p>
          {myRegistrations.length > 0 ? (
            <div className="space-y-2">
              {myRegistrations.slice(0, 4).map((reg) => (
                <div key={`${reg.kind}-${reg.id}`} className="flex items-center justify-between bg-zinc-800/50 px-4 py-2.5 rounded-xl">
                  <div className="flex items-center gap-3">
                    <CalendarCheck className="w-4 h-4 text-cyan-400" />
                    <span className="text-sm text-white">{reg.eventName || 'Event'}</span>
                  </div>
                  <span className={`text-[9px] font-bold uppercase px-2 py-0.5 rounded-full ${
                    reg.status === 'APPROVED' ? 'bg-green-500/10 text-green-400'
                    : 'bg-orange-500/10 text-orange-400'
                  }`}>{reg.status}</span>
                </div>
              ))}
            </div>
          ) : (
            <div className="bg-zinc-800/30 border border-zinc-800 px-4 py-3 rounded-xl">
              <p className="text-xs text-zinc-500">{events.length} event{events.length !== 1 ? 's' : ''} available — <button onClick={() => setTab('events')} className="text-yellow-500 font-bold">{t('admin.coach_view.view_events')}</button></p>
            </div>
          )}
        </div>
      )}

      {/* Quick Actions */}
      <div className="flex flex-wrap gap-2 pt-2 border-t border-zinc-800">
        <button onClick={() => setTab('invite')} className="flex items-center gap-1.5 px-4 py-2 bg-zinc-800 text-zinc-300 text-[10px] font-bold uppercase rounded-xl hover:bg-zinc-700 transition-all">
          <Ticket className="w-3 h-3" /> {t('admin.coach_view.share_invite_code')}
        </button>
        <button onClick={() => setTab('freeagents')} className="flex items-center gap-1.5 px-4 py-2 bg-zinc-800 text-zinc-300 text-[10px] font-bold uppercase rounded-xl hover:bg-zinc-700 transition-all">
          <Search className="w-3 h-3" /> {t('admin.coach_view.find_free_agents')}
        </button>
        <button onClick={() => setTab('profile')} className="flex items-center gap-1.5 px-4 py-2 bg-zinc-800 text-zinc-300 text-[10px] font-bold uppercase rounded-xl hover:bg-zinc-700 transition-all">
          <Edit3 className="w-3 h-3" /> {t('admin.coach_view.edit_profile')}
        </button>
      </div>
    </div>
  );
}
