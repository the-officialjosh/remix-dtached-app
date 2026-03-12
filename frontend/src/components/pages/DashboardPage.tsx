import React, { useState, useEffect, useCallback } from 'react';
import { motion } from 'motion/react';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import { formatRole } from '../../lib/utils';
import {
  Trophy,
  Users,
  Calendar,
  Shield,
  UserCircle,
  MailCheck,
  MailWarning,
  Send,
} from 'lucide-react';
import PlayerDashboard from './PlayerDashboard';
import AdminPage from './AdminPage';
import StaffDashboard from './StaffDashboard';
import CoachDashboardRefactored from '../coach/CoachDashboardRefactored';
import type { Player, TeamStandings, Game } from '../../types';
import { API_URL as API, fetchTournamentData } from '../../lib/api';

interface DashboardPageProps {
  onNavigate: (tab: string) => void;
}

export default function DashboardPage({ onNavigate }: DashboardPageProps) {
  const { user, isAuthenticated, resendConfirmation, isAdmin, isCoach, isStaff } = useAuth();
  const { t } = useLanguage();
  const [resending, setResending] = React.useState(false);
  const [resent, setResent] = React.useState(false);

  // Defense-in-depth: if not authenticated, don't render dashboard content
  if (!isAuthenticated || !user) {
    return null;
  }
  const [adminSubTab, setAdminSubTab] = useState<any>('overview');
  const [players, setPlayers] = useState<Player[]>([]);
  const [teams, setTeams] = useState<TeamStandings[]>([]);
  const [games, setGames] = useState<Game[]>([]);

  const isPlayer = user?.role === 'PLAYER';

  const loadData = useCallback(async () => {
    const token = localStorage.getItem('dtached_token');

    if (isAdmin && token) {
      try {
        const [adminPlayersRes, adminTeamsRes, adminGamesRes] = await Promise.all([
          fetch(`${API}/admin/players`, { headers: { Authorization: `Bearer ${token}` } }),
          fetch(`${API}/admin/teams`, { headers: { Authorization: `Bearer ${token}` } }),
          fetch(`${API}/admin/games`, { headers: { Authorization: `Bearer ${token}` } }),
        ]);

        const adminPlayers = adminPlayersRes.ok ? await adminPlayersRes.json() : [];
        const adminTeams = adminTeamsRes.ok ? await adminTeamsRes.json() : [];
        const adminGames = adminGamesRes.ok ? await adminGamesRes.json() : [];

        setPlayers(adminPlayers.map((player: any) => ({
          id: player.id,
          name: [player.firstName, player.lastName].filter(Boolean).join(' '),
          team_name: player.team?.name || '',
          number: player.number || 0,
          position: player.position || '',
          photo: player.photoUrl || player.photo_url,
          height: player.height,
          weight: player.weight,
          city: player.city,
          province_state: player.provinceState || player.province_state,
          total_yards: player.totalYards || player.total_yards || 0,
          total_catches: player.totalCatches || player.total_catches || 0,
          total_interceptions: player.totalInterceptions || player.total_interceptions || 0,
          total_touchdowns: player.totalTouchdowns || player.total_touchdowns || 0,
          total_pass_yards: player.totalPassYards || player.total_pass_yards || 0,
          total_pass_attempts: player.totalPassAttempts || player.total_pass_attempts || 0,
          total_pass_completions: player.totalPassCompletions || player.total_pass_completions || 0,
          total_sacks: player.totalSacks || player.total_sacks || 0,
          dob: player.dob,
          gender: player.gender,
          status: player.status,
          is_verified: player.isVerified ? 1 : player.is_verified ? 1 : 0,
          jersey_confirmed: player.jerseyConfirmed ? 1 : player.jersey_confirmed ? 1 : 0,
        })));
        setTeams(adminTeams);
        setGames(adminGames);
        return;
      } catch {
        // Fall back to public feeds below.
      }
    }

    const data = await fetchTournamentData('7v7');
    setPlayers(data.players);
    setTeams(data.teams);
    setGames(data.games);
  }, [isAdmin]);

  useEffect(() => {
    if (isAdmin) loadData();
  }, [isAdmin, loadData]);

  const handleResend = async () => {
    setResending(true);
    try {
      await resendConfirmation();
      setResent(true);
    } catch {
      // Silently handle
    } finally {
      setResending(false);
    }
  };

  return (
    <motion.div
      initial={{ opacity: 0, y: 20 }}
      animate={{ opacity: 1, y: 0 }}
      className="space-y-8"
    >
      {/* Email confirmation banner */}
      {user && !user.emailConfirmed && (
        <div className="flex items-center gap-4 px-6 py-4 bg-amber-500/10 border border-amber-500/30 rounded-2xl">
          <MailWarning className="w-6 h-6 text-amber-500 flex-shrink-0" />
          <div className="flex-1">
            <p className="text-sm font-bold text-amber-400">{t('dashboard.confirm_email')}</p>
            <p className="text-xs text-zinc-400 mt-0.5">{t('dashboard.check_inbox')} <strong className="text-white">{user.email}</strong></p>
          </div>
          <button
            onClick={handleResend}
            disabled={resending || resent}
            className="flex items-center gap-2 px-4 py-2 bg-amber-500/20 border border-amber-500/40 rounded-xl text-xs font-bold text-amber-400 hover:bg-amber-500/30 transition-all disabled:opacity-50"
          >
            <Send className="w-3 h-3" />
            {resent ? t('dashboard.sent') : resending ? t('dashboard.sending') : t('dashboard.resend')}
          </button>
        </div>
      )}

      {user?.emailConfirmed && (
        <div className="flex items-center gap-2 px-4 py-2 bg-green-500/10 border border-green-500/20 rounded-xl w-fit">
          <MailCheck className="w-4 h-4 text-green-500" />
          <span className="text-xs font-bold text-green-400">{t('dashboard.email_confirmed')}</span>
        </div>
      )}

      {/* Welcome header */}
      <div>
        <h1 className="text-4xl font-black text-white tracking-tighter italic uppercase">
          {t('dashboard.welcome')} {user?.firstName}
        </h1>
        <div className="flex items-center gap-3 mt-2">
          <span className="px-3 py-1 bg-yellow-500/10 text-yellow-500 rounded-full text-[10px] font-black uppercase tracking-widest border border-yellow-500/20 inline-flex items-center gap-1">
            <Shield className="w-3 h-3" />
            {formatRole(user?.role)}
          </span>
          <span className="text-sm text-zinc-500">{user?.email}</span>
        </div>
      </div>

      {/* Player-specific dashboard */}
      {isPlayer && (
        <div className="mt-4">
          <PlayerDashboard onNavigate={onNavigate} />
        </div>
      )}

      {/* Staff gets read-only ops console */}
      {isStaff && (
        <div className="mt-4">
          <StaffDashboard />
        </div>
      )}

      {/* Coach gets focused team dashboard */}
      {isCoach && !isAdmin && !isStaff && (
        <div className="mt-4">
          <CoachDashboardRefactored onUpdate={loadData} />
        </div>
      )}

      {/* Admin gets full management console */}
      {isAdmin && (
        <div className="mt-4 space-y-8">
          <AdminPage
            adminSubTab={adminSubTab}
            setAdminSubTab={setAdminSubTab}
            players={players}
            teams={teams}
            games={games}
            onUpdate={loadData}
          />
        </div>
      )}
    </motion.div>
  );
}
