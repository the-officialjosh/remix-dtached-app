import { useState, useEffect, useCallback } from 'react';
import { AnimatePresence } from 'motion/react';
import type { Player, TeamStandings, Game, TournamentEvent } from './types';
import { fetchTournamentData } from './lib/api';
import { api } from './lib/apiService';
import { useToast } from './hooks/useToast';
import { useAuth } from './lib/AuthContext';
import { useFeatureFlags } from './lib/useFeatureFlags';
import OnboardingProvider from './lib/onboarding/OnboardingProvider';
import OnboardingOverlay from './lib/onboarding/OnboardingOverlay';
import TeamModal from './components/team/TeamModal';
import PlayerProfileModal from './components/player/PlayerProfileModal';

import Providers from './app/Providers';
import Layout from './app/Layout';
import Router from './app/Router';
import {
  useEmailConfirmationHandler,
  useStripeRedirectHandler,
} from './app/postLoginHandlers';

// ─── URL ↔ Tab mapping ───
const TAB_TO_PATH: Record<string, string> = {
  home: '/',
  stats: '/leaderboard',
  standings: '/standings',
  schedule: '/schedule',
  media: '/media',
  live: '/live',
  register: '/events',
  contact: '/contact',
  login: '/login',
  signup: '/register',
  dashboard: '/dashboard',
  'forgot-password': '/forgot-password',
  'reset-password': '/reset-password',
  'role-select': '/role-select',
  'invite': '/invite',
  privacy: '/privacy',
  terms: '/terms',
  help: '/help',
  rules: '/rules',
};

const PATH_TO_TAB: Record<string, string> = Object.fromEntries(
  Object.entries(TAB_TO_PATH).map(([tab, path]) => [path, tab])
);

function getTabFromPath(pathname: string): string {
  return PATH_TO_TAB[pathname] || 'home';
}

function AppContent() {
  const { isAuthenticated, user } = useAuth();
  useFeatureFlags();
  const { showToast, ToastOverlay } = useToast();
  const [activeTab, setActiveTabRaw] = useState<string>(() => getTabFromPath(window.location.pathname));

  const [tournamentType, setTournamentType] = useState<'7v7' | 'Flag'>('7v7');
  const [players, setPlayers] = useState<Player[]>([]);
  const [teams, setTeams] = useState<TeamStandings[]>([]);
  const [games, setGames] = useState<Game[]>([]);
  const [publishedEvents, setPublishedEvents] = useState<TournamentEvent[]>([]);
  const [selectedPlayer, setSelectedPlayer] = useState<Player | null>(null);
  const [selectedTeam, setSelectedTeam] = useState<TeamStandings | null>(null);
  const [loading, setLoading] = useState(true);
  const [expandedCategories, setExpandedCategories] = useState<Record<string, boolean>>({});
  const [resetToken, setResetToken] = useState<string | null>(null);
  const [pendingEventId, setPendingEventId] = useState<number | null>(null);

  // Wrap setActiveTab to also update the URL
  const setActiveTab = useCallback((tab: string) => {
    setActiveTabRaw(tab);
    const path = TAB_TO_PATH[tab] || '/';
    if (window.location.pathname !== path) {
      window.history.pushState({ tab }, '', path);
    }
    window.scrollTo(0, 0);
  }, []);

  // Listen for browser back/forward
  useEffect(() => {
    const onPopState = (e: PopStateEvent) => {
      const tab = e.state?.tab || getTabFromPath(window.location.pathname);
      setActiveTabRaw(tab);
      window.scrollTo(0, 0);
    };
    window.addEventListener('popstate', onPopState);
    // Replace the initial history entry with state so back works
    window.history.replaceState({ tab: activeTab }, '', window.location.pathname + window.location.search);
    return () => window.removeEventListener('popstate', onPopState);
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const toggleCategory = (key: string) => {
    setExpandedCategories(prev => ({ ...prev, [key]: !prev[key] }));
  };

  const loadData = useCallback(async () => {
    const [data, eventsRes] = await Promise.all([
      fetchTournamentData(tournamentType),
      api.events.getPublished().catch((err) => { console.warn('Failed to load published events:', err.message); return []; })
    ]);
    setPlayers(data.players);
    setGames(data.games);
    setTeams(data.teams);
    setPublishedEvents(eventsRes);
    setLoading(false);
  }, [tournamentType]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  // URL side-effect handlers (email confirmation + Stripe redirects)
  useEmailConfirmationHandler(showToast, setActiveTab, setResetToken);
  useStripeRedirectHandler(showToast, setActiveTab);

  // After login: redirect to dashboard (or role selection if needed)
  useEffect(() => {
    if (isAuthenticated && (activeTab === 'login' || activeTab === 'signup')) {
      if (user?.needsRole) {
        setActiveTab('role-select');
      } else {
        setActiveTab('dashboard');
      }
    }
  }, [isAuthenticated, activeTab, user?.needsRole]);

  // After role selection: go to dashboard
  useEffect(() => {
    if (isAuthenticated && user && !user.needsRole && activeTab === 'role-select') {
      setActiveTab('dashboard');
    }
  }, [isAuthenticated, user, activeTab]);

  // Route guard: redirect unauthenticated users away from protected routes
  useEffect(() => {
    const protectedTabs = ['dashboard', 'role-select'];
    if (!isAuthenticated && protectedTabs.includes(activeTab)) {
      setActiveTab('login');
    }
  }, [isAuthenticated, activeTab]);

  if (loading) return (
    <div className="min-h-screen bg-surface flex items-center justify-center">
      <div className="w-12 h-12 border-4 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
    </div>
  );

  return (
    <OnboardingProvider userId={user?.userId} userRole={user?.role ?? undefined}>
      <Layout
        activeTab={activeTab}
        setActiveTab={setActiveTab}
        tournamentType={tournamentType}
        setTournamentType={setTournamentType}
        publishedEvents={publishedEvents}
      >
        <Router
          activeTab={activeTab}
          setActiveTab={setActiveTab}
          players={players}
          teams={teams}
          games={games}
          publishedEvents={publishedEvents}
          expandedCategories={expandedCategories}
          toggleCategory={toggleCategory}
          selectedPlayer={selectedPlayer}
          setSelectedPlayer={setSelectedPlayer}
          selectedTeam={selectedTeam}
          setSelectedTeam={setSelectedTeam}
          pendingEventId={pendingEventId}
          setPendingEventId={setPendingEventId}
          resetToken={resetToken}
          setResetToken={setResetToken}
          tournamentType={tournamentType}
        />
      </Layout>

      {/* Team Modal */}
      <AnimatePresence>
        {selectedTeam && (
          <TeamModal
            team={selectedTeam}
            onClose={() => setSelectedTeam(null)}
            onPlayerClick={(p) => {
              setSelectedTeam(null);
              setSelectedPlayer(p);
            }}
          />
        )}
      </AnimatePresence>

      {/* Player Profile Modal */}
      <AnimatePresence>
        {selectedPlayer && (
          <PlayerProfileModal
            player={selectedPlayer}
            onClose={() => setSelectedPlayer(null)}
          />
        )}
      </AnimatePresence>

      {ToastOverlay}
      <OnboardingOverlay />
    </OnboardingProvider>
  );
}

export default function App() {
  return (
    <Providers>
      <AppContent />
    </Providers>
  );
}
