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
  MailWarning,
  Send,
  Sparkles,
  X,
} from 'lucide-react';
import PlayerDashboard from './PlayerDashboard';
import AdminPage from './AdminPage';
import StaffDashboard from './StaffDashboard';
import CoachDashboard from '../coach/CoachDashboard';
import type { AdminPlayer, Player, TeamStandings, Game } from '../../types';
import { API_URL as API, fetchTournamentData } from '../../lib/api';
import { useOnboarding } from '../../lib/onboarding/useOnboarding';

interface DashboardPageProps {
  onNavigate: (tab: string) => void;
}

export default function DashboardPage({ onNavigate }: DashboardPageProps) {
  const { user, token, isAuthenticated, resendConfirmation, isAdmin, isCoach, isStaff } = useAuth();
  const { t } = useLanguage();
  const { replayTour } = useOnboarding();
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

  // Tutorial banner logic
  const tutorialDismissKey = `dtached_tutorial_dismissed_${user.userId}`;
  const [tutorialDismissed, setTutorialDismissed] = useState(() =>
    localStorage.getItem(tutorialDismissKey) === 'true'
  );

  const isNewUser = (() => {
    if (!user.createdAt) return false;
    const created = new Date(user.createdAt);
    const now = new Date();
    const diffMs = now.getTime() - created.getTime();
    const diffDays = diffMs / (1000 * 60 * 60 * 24);
    return diffDays < 7;
  })();

  const showTutorialBanner = isNewUser && !tutorialDismissed && !isAdmin;

  const dismissTutorial = () => {
    localStorage.setItem(tutorialDismissKey, 'true');
    setTutorialDismissed(true);
  };

  const loadData = useCallback(async () => {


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

        setPlayers(adminPlayers.map((player: AdminPlayer) => ({
          id: player.id,
          name: [player.firstName, player.lastName].filter(Boolean).join(' '),
          teamName: player.team?.name || '',
          number: player.number || 0,
          position: player.position || '',
          photo: player.photoUrl,
          height: player.height,
          weight: player.weight,
          city: player.city,
          provinceState: player.provinceState,
          totalYards: player.totalYards || 0,
          totalCatches: player.totalCatches || 0,
          totalInterceptions: player.totalInterceptions || 0,
          totalTouchdowns: player.totalTouchdowns || 0,
          totalPassYards: player.totalPassYards || 0,
          totalPassAttempts: player.totalPassAttempts || 0,
          totalPassCompletions: player.totalPassCompletions || 0,
          totalSacks: player.totalSacks || 0,
          dob: player.dob,
          gender: player.gender,
          status: player.status,
          isVerified: player.isVerified ? 1 : 0,
          jerseyConfirmed: player.jerseyConfirmed ? 1 : 0,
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
      {/* Email confirmation banner — flush thin bar on mobile, spaced card on desktop */}
      {user && !user.emailConfirmed && user.accountType !== 'google' && (
        <div className="-mx-4 px-4 py-1.5 md:mx-0 md:px-6 md:py-4 bg-amber-500/10 border-b border-amber-500/30 md:border md:rounded-2xl flex items-center gap-2 md:gap-4">
          <MailWarning className="w-3.5 h-3.5 md:w-6 md:h-6 text-amber-500 flex-shrink-0" />
          <p className="flex-1 min-w-0 text-[11px] md:text-sm font-bold text-amber-400 truncate">
            <span>{t('dashboard.confirm_email')}</span>
            <span className="hidden md:inline text-xs text-zinc-400 font-normal ml-2">{t('dashboard.check_inbox')} <strong className="text-white">{user.email}</strong></span>
          </p>
          <button
            onClick={handleResend}
            disabled={resending || resent}
            className="flex items-center gap-1 md:gap-2 px-2.5 py-1 md:px-4 md:py-2 bg-amber-500/20 border border-amber-500/40 rounded-md md:rounded-xl text-[10px] md:text-xs font-bold text-amber-400 hover:bg-amber-500/30 transition-all disabled:opacity-50 shrink-0"
          >
            <Send className="w-3 h-3" />
            {resent ? t('dashboard.sent') : resending ? t('dashboard.sending') : t('dashboard.resend')}
          </button>
        </div>
      )}

      {/* Tutorial banner — visible for new users (< 7 days), compact on mobile */}
      {showTutorialBanner && (
        <div className="flex items-center gap-2 md:gap-4 px-3 py-2 md:px-6 md:py-4 bg-cyan-500/10 border border-cyan-500/30 rounded-xl md:rounded-2xl">
          <Sparkles className="w-4 h-4 md:w-6 md:h-6 text-cyan-400 flex-shrink-0" />
          <div className="flex-1 min-w-0">
            <p className="text-xs md:text-sm font-bold text-cyan-300 truncate">{t('dashboard.tutorial_banner_title')}</p>
            <p className="hidden md:block text-xs text-zinc-400 mt-0.5">{t('dashboard.tutorial_banner_desc')}</p>
          </div>
          <button
            onClick={() => replayTour()}
            className="flex items-center gap-1.5 md:gap-2 px-3 py-1.5 md:px-4 md:py-2 bg-cyan-500/20 border border-cyan-500/40 rounded-lg md:rounded-xl text-[10px] md:text-xs font-bold text-cyan-300 hover:bg-cyan-500/30 transition-all whitespace-nowrap shrink-0"
          >
            <Sparkles className="w-3 h-3" />
            {t('dashboard.tutorial_start')}
          </button>
          <button
            onClick={dismissTutorial}
            className="p-1.5 text-zinc-500 hover:text-zinc-300 transition-colors flex-shrink-0"
            aria-label={t('dashboard.tutorial_dismiss')}
          >
            <X className="w-4 h-4" />
          </button>
        </div>
      )}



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
          <CoachDashboard onUpdate={loadData} />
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
