import { useState, useEffect, useCallback } from 'react';
import type { Player, TeamStandings, Game, TournamentEvent } from './types';
import { fetchTournamentData } from './lib/api';
import { api } from './lib/api';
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

// Dynamic-slug routes — one tab key per entity, slug stashed on state.
// Matches /events/:slug, /teams/:slug, /players/:slug.
const SLUG_ROUTE_RX = /^\/(events|teams|players)\/([^/]+)$/;

// Event recap page — /events/:slug/recap (G.14 / #810). Matched before
// SLUG_ROUTE_RX so "recap" isn't swallowed as a slug segment.
const EVENT_RECAP_RX = /^\/events\/([^/]+)\/recap$/;

// Staff live-scoring portal — /staff/score/:gameId (plan C.1 / #737).
// Reuses the publicSlug slot to carry the gameId so the single-slug
// Router contract stays unchanged.
const STAFF_SCORE_RX = /^\/staff\/score\/(\d+)$/;

// Game detail — /games/:id (public) and /admin/games/:id (admin).
// A.7 / #729. Both reuse the publicSlug slot to carry the numeric gameId.
const ADMIN_GAME_DETAIL_RX = /^\/admin\/games\/(\d+)$/;
const PUBLIC_GAME_DETAIL_RX = /^\/games\/(\d+)$/;

function getTabFromPath(pathname: string): { tab: string; publicSlug: string | null } {
  const staffMatch = STAFF_SCORE_RX.exec(pathname);
  if (staffMatch) {
    return { tab: 'staff-score', publicSlug: staffMatch[1] };
  }
  const adminGameMatch = ADMIN_GAME_DETAIL_RX.exec(pathname);
  if (adminGameMatch) {
    return { tab: 'admin-game-detail', publicSlug: adminGameMatch[1] };
  }
  const publicGameMatch = PUBLIC_GAME_DETAIL_RX.exec(pathname);
  if (publicGameMatch) {
    return { tab: 'game-detail', publicSlug: publicGameMatch[1] };
  }
  const recapMatch = EVENT_RECAP_RX.exec(pathname);
  if (recapMatch) {
    return { tab: 'public-event-recap', publicSlug: decodeURIComponent(recapMatch[1]) };
  }
  const m = SLUG_ROUTE_RX.exec(pathname);
  if (m) {
    const entity = m[1];
    const slug = decodeURIComponent(m[2]);
    if (entity === 'events') return { tab: 'public-event', publicSlug: slug };
    if (entity === 'teams') return { tab: 'public-team', publicSlug: slug };
    return { tab: 'public-player', publicSlug: slug };
  }
  return { tab: PATH_TO_TAB[pathname] || 'home', publicSlug: null };
}

function AppContent() {
  const { isAuthenticated, user } = useAuth();
  useFeatureFlags();
  const { showToast, ToastOverlay } = useToast();
  const initial = getTabFromPath(window.location.pathname);
  const [activeTab, setActiveTabRaw] = useState<string>(() => initial.tab);
  const [publicSlug, setPublicSlug] = useState<string | null>(() => initial.publicSlug);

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
    // Named-tab navigation always clears the dynamic slug — public pages set
    // activeTab to 'public-event' / 'public-team' / 'public-player' directly
    // via popstate / initial parse, not via this setter.
    setPublicSlug(null);
    const path = TAB_TO_PATH[tab] || '/';
    if (window.location.pathname !== path) {
      const params = new URLSearchParams(window.location.search);
      const inviteCode = window.location.pathname === '/invite'
        ? params.get('code') || params.get('invite')
        : window.history.state?.inviteCode;
      const authStep = ['login', 'signup', 'role-select'].includes(tab);
      const dest = tab === 'invite' && inviteCode ? '/invite?code=' + encodeURIComponent(inviteCode) : path;
      window.history.pushState({ tab, publicSlug: null, inviteCode: authStep ? inviteCode : null }, '', dest);
    }
    window.scrollTo(0, 0);
  }, []);

  // Listen for browser back/forward
  useEffect(() => {
    const onPopState = (e: PopStateEvent) => {
      const next = e.state?.tab
        ? { tab: e.state.tab as string, publicSlug: (e.state.publicSlug as string | null) ?? null }
        : getTabFromPath(window.location.pathname);
      setActiveTabRaw(next.tab);
      setPublicSlug(next.publicSlug);
      window.scrollTo(0, 0);
    };
    window.addEventListener('popstate', onPopState);
    // Replace the initial history entry with state so back works
    window.history.replaceState({ ...window.history.state, ...getTabFromPath(window.location.pathname) }, '', window.location.pathname + window.location.search);
    return () => window.removeEventListener('popstate', onPopState);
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

  // Return to the pending invite for explicit confirmation once the account has a role.
  useEffect(() => {
    if (!isAuthenticated || !user || !['login', 'signup', 'role-select'].includes(activeTab)) return;
    if (user.needsRole) {
      if (activeTab !== 'role-select') setActiveTab('role-select');
    } else {
      setActiveTab(window.history.state?.inviteCode ? 'invite' : 'dashboard');
    }
  }, [isAuthenticated, user, activeTab, setActiveTab]);

  // Route guard: redirect unauthenticated users away from protected routes
  useEffect(() => {
    const protectedTabs = ['dashboard', 'role-select'];
    if (!isAuthenticated && protectedTabs.includes(activeTab)) {
      setActiveTab('login');
    }
  }, [isAuthenticated, activeTab, setActiveTab]);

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
          publicSlug={publicSlug}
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
      <TeamModal
        team={selectedTeam}
        open={!!selectedTeam}
        onClose={() => setSelectedTeam(null)}
        onPlayerClick={(p) => {
          setSelectedTeam(null);
          setSelectedPlayer(p);
        }}
      />

      {/* Player Profile Modal */}
      <PlayerProfileModal
        player={selectedPlayer}
        open={!!selectedPlayer}
        onClose={() => setSelectedPlayer(null)}
      />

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
