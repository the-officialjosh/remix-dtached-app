import React, { useState, useEffect } from 'react';
import { useAuth } from '../../lib/AuthContext';
import { API_URL as API } from '../../lib/api';
import { formatRole } from '../../lib/utils';
import {
  LayoutDashboard, Users, Trophy, UserCheck, Gamepad2, Shield,
  AlertTriangle, Search, Eye, TrendingUp, Activity
} from 'lucide-react';

type StaffTab = 'overview' | 'players' | 'teams' | 'games';

/* ─── Stat Card ─── */
function StatCard({ label, value, icon: Icon, color, onClick }: {
  label: string; value: number | string; icon: any; color: string; onClick?: () => void;
}) {
  return (
    <button
      onClick={onClick}
      className={`bg-zinc-900 border border-zinc-800 rounded-2xl p-5 text-left transition-all ${onClick ? 'hover:border-zinc-700 cursor-pointer' : 'cursor-default'}`}
    >
      <div className="flex items-center justify-between mb-3">
        <div className={`w-10 h-10 rounded-xl flex items-center justify-center bg-zinc-800/80`}>
          <Icon className={`w-5 h-5 ${color}`} />
        </div>
      </div>
      <p className="text-3xl font-black text-white tracking-tight">{value ?? 0}</p>
      <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest mt-1">{label}</p>
    </button>
  );
}

export default function StaffDashboard() {
  const { user, token } = useAuth();
  const [tab, setTab] = useState<StaffTab>('overview');
  const [stats, setStats] = useState<any>(null);
  const [players, setPlayers] = useState<any[]>([]);
  const [teams, setTeams] = useState<any[]>([]);
  const [games, setGames] = useState<any[]>([]);
  const [search, setSearch] = useState('');

  const headers = { Authorization: `Bearer ${token}` };

  useEffect(() => {
    if (!token) return;
    fetch(`${API}/staff/dashboard`, { headers }).then(r => r.ok ? r.json() : null).then(setStats).catch(() => {});
  }, [token]);

  useEffect(() => {
    if (!token) return;
    if (tab === 'players' && players.length === 0) {
      fetch(`${API}/staff/players`, { headers }).then(r => r.ok ? r.json() : []).then(setPlayers).catch(() => {});
    }
    if (tab === 'teams' && teams.length === 0) {
      fetch(`${API}/staff/teams`, { headers }).then(r => r.ok ? r.json() : []).then(setTeams).catch(() => {});
    }
    if (tab === 'games' && games.length === 0) {
      fetch(`${API}/staff/games`, { headers }).then(r => r.ok ? r.json() : []).then(setGames).catch(() => {});
    }
  }, [tab, token]);

  const tabs: { key: StaffTab; label: string; icon: any }[] = [
    { key: 'overview', label: 'Overview', icon: LayoutDashboard },
    { key: 'players', label: 'Players', icon: UserCheck },
    { key: 'teams', label: 'Teams', icon: Trophy },
    { key: 'games', label: 'Games', icon: Gamepad2 },
  ];

  const filteredPlayers = players.filter(p =>
    !search || `${p.firstName} ${p.lastName} ${p.email} ${p.team || ''}`.toLowerCase().includes(search.toLowerCase())
  );
  const filteredTeams = teams.filter(t =>
    !search || `${t.name} ${t.abbreviation || ''} ${t.division || ''}`.toLowerCase().includes(search.toLowerCase())
  );

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex items-center justify-between flex-wrap gap-4">
        <div className="flex items-center gap-4">
          <h2 className="text-4xl font-black text-white tracking-tighter italic uppercase">Staff Console</h2>
          <span className="px-3 py-1 bg-cyan-500/10 text-cyan-400 rounded-full text-[10px] font-black uppercase tracking-widest border border-cyan-500/20 inline-flex items-center gap-1">
            <Shield className="w-3 h-3" /> {formatRole(user?.role)}
          </span>
        </div>
        <p className="text-xs text-zinc-500">Read-only operational view</p>
      </div>

      {/* Tab bar */}
      <div className="flex gap-1 bg-zinc-900 p-1 rounded-2xl border border-zinc-800 overflow-x-auto">
        {tabs.map((t) => (
          <button
            key={t.key}
            onClick={() => { setTab(t.key); setSearch(''); }}
            className={`flex items-center gap-1.5 px-4 py-2 rounded-xl text-[10px] font-black uppercase tracking-widest transition-all whitespace-nowrap ${tab === t.key ? 'bg-cyan-500 text-black' : 'text-zinc-500 hover:text-white'}`}
          >
            <t.icon className="w-3 h-3" /> {t.label}
          </button>
        ))}
      </div>

      {/* Content */}
      {tab === 'overview' && (
        <div className="space-y-8">
          {stats ? (
            <>
              <div>
                <div className="flex items-center gap-2 mb-4">
                  <TrendingUp className="w-4 h-4 text-cyan-400" />
                  <h3 className="text-sm font-black text-white uppercase tracking-widest">Platform Overview</h3>
                </div>
                <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
                  <StatCard label="Total Users" value={stats.totalUsers} icon={Users} color="text-blue-400" onClick={() => setTab('players')} />
                  <StatCard label="Teams" value={stats.totalTeams} icon={Trophy} color="text-yellow-500" onClick={() => setTab('teams')} />
                  <StatCard label="Players" value={stats.totalPlayers} icon={UserCheck} color="text-green-400" onClick={() => setTab('players')} />
                  <StatCard label="Games" value={stats.totalGames} icon={Gamepad2} color="text-pink-400" onClick={() => setTab('games')} />
                </div>
              </div>
              <div>
                <div className="flex items-center gap-2 mb-4">
                  <Activity className="w-4 h-4 text-orange-400" />
                  <h3 className="text-sm font-black text-white uppercase tracking-widest">Needs Attention</h3>
                </div>
                <div className="grid grid-cols-2 lg:grid-cols-3 gap-4">
                  <StatCard label="Unverified Players" value={stats.unverifiedPlayers ?? 0} icon={AlertTriangle} color="text-amber-400" onClick={() => setTab('players')} />
                </div>
              </div>
            </>
          ) : (
            <div className="flex items-center justify-center py-20">
              <div className="animate-pulse text-zinc-600 text-sm">Loading dashboard…</div>
            </div>
          )}

          {/* Staff Permissions Note */}
          <div className="bg-cyan-500/5 border border-cyan-500/20 rounded-2xl p-5 space-y-2">
            <h4 className="text-xs font-black text-cyan-400 uppercase tracking-widest">Your Permissions</h4>
            <ul className="text-xs text-zinc-400 space-y-1">
              <li className="flex items-center gap-2"><Eye className="w-3 h-3 text-green-400" /> View players, teams, games, and events</li>
              <li className="flex items-center gap-2"><Eye className="w-3 h-3 text-green-400" /> View platform statistics</li>
              <li className="flex items-center gap-2"><AlertTriangle className="w-3 h-3 text-zinc-600" /> Cannot create, edit, or delete resources</li>
              <li className="flex items-center gap-2"><AlertTriangle className="w-3 h-3 text-zinc-600" /> Cannot manage user roles or settings</li>
            </ul>
          </div>
        </div>
      )}

      {tab === 'players' && (
        <div className="bg-zinc-900 border border-zinc-800 rounded-3xl p-6 space-y-5">
          <div className="flex items-center justify-between flex-wrap gap-3">
            <h3 className="text-sm font-black text-white uppercase tracking-widest">All Players</h3>
            <div className="relative">
              <Search className="w-3.5 h-3.5 text-zinc-500 absolute left-3 top-1/2 -translate-y-1/2" />
              <input
                value={search} onChange={e => setSearch(e.target.value)}
                placeholder="Search players..."
                className="bg-zinc-800 border border-zinc-700 rounded-xl pl-9 pr-4 py-2 text-xs text-white focus:border-cyan-500/50 focus:outline-none w-60"
              />
            </div>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-xs">
              <thead>
                <tr className="border-b border-zinc-800 text-zinc-500 uppercase tracking-widest">
                  <th className="text-left py-3 px-2 font-bold">Name</th>
                  <th className="text-left py-3 px-2 font-bold">Team</th>
                  <th className="text-left py-3 px-2 font-bold">Position</th>
                  <th className="text-left py-3 px-2 font-bold">#</th>
                  <th className="text-left py-3 px-2 font-bold">Verified</th>
                </tr>
              </thead>
              <tbody>
                {filteredPlayers.map((p: any) => (
                  <tr key={p.id} className="border-b border-zinc-800/50 hover:bg-zinc-800/30 transition-colors">
                    <td className="py-3 px-2 text-white font-medium">{p.firstName} {p.lastName}</td>
                    <td className="py-3 px-2 text-zinc-400">{p.team || '—'}</td>
                    <td className="py-3 px-2 text-zinc-400">{p.position || '—'}</td>
                    <td className="py-3 px-2 text-zinc-400">{p.number || '—'}</td>
                    <td className="py-3 px-2">
                      <span className={`px-2 py-0.5 rounded text-[9px] font-black uppercase ${p.isVerified ? 'bg-green-500/10 text-green-400' : 'bg-amber-500/10 text-amber-400'}`}>
                        {p.isVerified ? 'Yes' : 'No'}
                      </span>
                    </td>
                  </tr>
                ))}
                {filteredPlayers.length === 0 && (
                  <tr><td colSpan={5} className="py-8 text-center text-zinc-600">No players found.</td></tr>
                )}
              </tbody>
            </table>
          </div>
          <p className="text-[10px] text-zinc-600">{filteredPlayers.length} player{filteredPlayers.length !== 1 ? 's' : ''}</p>
        </div>
      )}

      {tab === 'teams' && (
        <div className="bg-zinc-900 border border-zinc-800 rounded-3xl p-6 space-y-5">
          <div className="flex items-center justify-between flex-wrap gap-3">
            <h3 className="text-sm font-black text-white uppercase tracking-widest">All Teams</h3>
            <div className="relative">
              <Search className="w-3.5 h-3.5 text-zinc-500 absolute left-3 top-1/2 -translate-y-1/2" />
              <input
                value={search} onChange={e => setSearch(e.target.value)}
                placeholder="Search teams..."
                className="bg-zinc-800 border border-zinc-700 rounded-xl pl-9 pr-4 py-2 text-xs text-white focus:border-cyan-500/50 focus:outline-none w-60"
              />
            </div>
          </div>
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {filteredTeams.map((t: any) => (
              <div key={t.id} className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-4 space-y-3">
                <div className="flex items-center gap-3">
                  {t.logoUrl ? (
                    <img src={t.logoUrl} alt={t.name} className="w-10 h-10 rounded-xl object-cover" />
                  ) : (
                    <div className="w-10 h-10 rounded-xl bg-zinc-700 flex items-center justify-center">
                      <Trophy className="w-5 h-5 text-zinc-500" />
                    </div>
                  )}
                  <div>
                    <p className="text-sm font-bold text-white">{t.name}</p>
                    {t.abbreviation && <p className="text-[10px] text-zinc-500 font-mono">{t.abbreviation}</p>}
                  </div>
                </div>
                <div className="flex items-center gap-3 text-[10px] text-zinc-500">
                  <span>{t.division || 'No Division'}</span>
                  <span className="text-zinc-700">•</span>
                  <span>{t.playerCount} players</span>
                  <span className="text-zinc-700">•</span>
                  <span className={`px-1.5 py-0.5 rounded font-bold uppercase ${t.status === 'APPROVED' ? 'bg-green-500/10 text-green-400' : t.status === 'PENDING' ? 'bg-amber-500/10 text-amber-400' : 'bg-zinc-700 text-zinc-400'}`}>
                    {t.status || 'Active'}
                  </span>
                </div>
              </div>
            ))}
            {filteredTeams.length === 0 && (
              <p className="text-zinc-600 text-xs col-span-full text-center py-8">No teams found.</p>
            )}
          </div>
        </div>
      )}

      {tab === 'games' && (
        <div className="bg-zinc-900 border border-zinc-800 rounded-3xl p-6 space-y-5">
          <h3 className="text-sm font-black text-white uppercase tracking-widest">All Games</h3>
          <div className="overflow-x-auto">
            <table className="w-full text-xs">
              <thead>
                <tr className="border-b border-zinc-800 text-zinc-500 uppercase tracking-widest">
                  <th className="text-left py-3 px-2 font-bold">Home</th>
                  <th className="text-center py-3 px-2 font-bold">Score</th>
                  <th className="text-left py-3 px-2 font-bold">Away</th>
                  <th className="text-left py-3 px-2 font-bold">Status</th>
                  <th className="text-left py-3 px-2 font-bold">Date</th>
                </tr>
              </thead>
              <tbody>
                {games.map((g: any) => (
                  <tr key={g.id} className="border-b border-zinc-800/50 hover:bg-zinc-800/30 transition-colors">
                    <td className="py-3 px-2 text-white font-medium">{g.homeTeam || '—'}</td>
                    <td className="py-3 px-2 text-center text-white font-black">{g.homeScore ?? 0} - {g.awayScore ?? 0}</td>
                    <td className="py-3 px-2 text-white font-medium">{g.awayTeam || '—'}</td>
                    <td className="py-3 px-2">
                      <span className={`px-2 py-0.5 rounded text-[9px] font-black uppercase ${g.status === 'FINAL' ? 'bg-green-500/10 text-green-400' : g.status === 'LIVE' ? 'bg-red-500/10 text-red-400' : 'bg-zinc-700 text-zinc-400'}`}>
                        {g.status || 'Scheduled'}
                      </span>
                    </td>
                    <td className="py-3 px-2 text-zinc-400">{g.gameDate ? new Date(g.gameDate).toLocaleDateString() : '—'}</td>
                  </tr>
                ))}
                {games.length === 0 && (
                  <tr><td colSpan={5} className="py-8 text-center text-zinc-600">No games found.</td></tr>
                )}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
}
