import React, { useState, useEffect, useCallback, Suspense } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import type { Player, TeamStandings, Game, TournamentEvent } from './types';
import { API_URL, fetchTournamentData } from './lib/api';

// --- Auth ---
import { AuthProvider, useAuth } from './lib/AuthContext';
import { ThemeProvider } from './lib/ThemeContext';

// --- Layout ---
import Header from './components/layout/Header';
import Footer from './components/layout/Footer';
import LanguagePicker from './components/layout/LanguagePicker';
import { LanguageProvider } from './lib/LanguageContext';

// --- Critical-path pages (eager) ---
import HomePage from './components/pages/HomePage';
import LeaderboardPage from './components/pages/LeaderboardPage';
import StandingsPage from './components/pages/StandingsPage';
import SchedulePage from './components/pages/SchedulePage';
import LivePage from './components/pages/LivePage';
import LoginPage from './components/pages/LoginPage';
import ForgotPasswordPage from './components/pages/ForgotPasswordPage';
import ResetPasswordPage from './components/pages/ResetPasswordPage';
import ForceResetPasswordPage from './components/pages/ForceResetPasswordPage';
import RoleSelectionPage from './components/pages/RoleSelectionPage';
import AccountTypeSelection from './components/pages/AccountTypeSelection';

// --- Heavy / role-gated pages (lazy) ---
const AdminPage = React.lazy(() => import('./components/pages/AdminPage'));
const DashboardPage = React.lazy(() => import('./components/pages/DashboardPage'));
const EventsPage = React.lazy(() => import('./components/pages/EventsPage'));
const ContactPage = React.lazy(() => import('./components/pages/ContactPage'));
const MediaPage = React.lazy(() => import('./components/pages/MediaPage'));
const RegisterPage = React.lazy(() => import('./components/pages/RegisterPage'));
const InviteRedeemPage = React.lazy(() => import('./components/pages/InviteRedeemPage'));
const PrivacyPage = React.lazy(() => import('./components/pages/PrivacyPage'));
const TermsPage = React.lazy(() => import('./components/pages/TermsPage'));
const HelpPage = React.lazy(() => import('./components/pages/HelpPage'));
const RulesPage = React.lazy(() => import('./components/pages/RulesPage'));

// --- Feature Components ---
import TeamModal from './components/team/TeamModal';
import PlayerProfileModal from './components/player/PlayerProfileModal';
import { useFeatureFlags } from './lib/useFeatureFlags';
import OnboardingProvider from './lib/onboarding/OnboardingProvider';
import OnboardingOverlay from './lib/onboarding/OnboardingOverlay';

// --- Page loading spinner ---
const PageSpinner = () => (
  <div className="flex items-center justify-center py-32">
    <div className="w-10 h-10 border-4 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
  </div>
);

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
  const { isAuthenticated, isImpersonating, user, logout } = useAuth();
  const flags = useFeatureFlags();
  const [activeTab, setActiveTabRaw] = useState<string>(() => getTabFromPath(window.location.pathname));

  const [tournamentType, setTournamentType] = useState<'7v7' | 'Flag'>('7v7');
  const [players, setPlayers] = useState<Player[]>([]);
  const [teams, setTeams] = useState<TeamStandings[]>([]);
  const [games, setGames] = useState<Game[]>([]);
  const [publishedEvents, setPublishedEvents] = useState<TournamentEvent[]>([]);
  const [selectedPlayer, setSelectedPlayer] = useState<Player | null>(null);
  const [selectedTeam, setSelectedTeam] = useState<TeamStandings | null>(null);
  const [loading, setLoading] = useState(true);
  const [notifications, setNotifications] = useState<{ id: number; msg: string }[]>([]);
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
  }, []);

  const toggleCategory = (key: string) => {
    setExpandedCategories(prev => ({ ...prev, [key]: !prev[key] }));
  };

  const loadData = useCallback(async () => {
    const [data, eventsRes] = await Promise.all([
      fetchTournamentData(tournamentType),
      fetch(`${API_URL}/events/published`).then(r => r.ok ? r.json() : []).catch((err) => { console.warn('Failed to load published events:', err.message); return []; })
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

  // Handle email confirmation token from URL
  useEffect(() => {
    const params = new URLSearchParams(window.location.search);
    const resetTokenParam =
      params.get('reset_token') ||
      (window.location.pathname.includes('reset-password') ? params.get('token') : null);
    const token = params.get('token');

    if (token && !resetTokenParam) {
      fetch(`${API_URL}/auth/confirm?token=${token}`)
        .then(res => {
          if (res.ok) {
            addNotification('Email confirmed successfully!');
          } else {
            addNotification('Email confirmation failed or expired.');
          }
        })
        .catch(() => addNotification('Email confirmation failed.'));
      // Clean URL
      window.history.replaceState({}, '', window.location.pathname);
    }

    // Handle password reset token from URL
    if (resetTokenParam) {
      setResetToken(resetTokenParam);
      setActiveTab('reset-password');
      window.history.replaceState({}, '', '/');
    }
  }, []);

  // Handle Stripe payment redirect (?payment=success / ?payment=cancelled)
  useEffect(() => {
    const params = new URLSearchParams(window.location.search);
    const paymentStatus = params.get('payment');
    if (paymentStatus === 'success') {
      addNotification('✅ Payment successful! Your account has been updated.');
      setActiveTab('dashboard');
      window.history.replaceState({}, '', '/dashboard');
    } else if (paymentStatus === 'cancelled') {
      addNotification('Payment was cancelled. No charge was made.');
      setActiveTab('dashboard');
      window.history.replaceState({}, '', '/dashboard');
    }
  }, []);

  // After login: redirect to dashboard (or role selection if needed)
  useEffect(() => {
    if (isAuthenticated && (activeTab === 'login' || activeTab === 'signup')) {
      if (user?.needsRole) {
        setActiveTab('role-select');
      } else {
        setActiveTab('dashboard');
      }
      // Language/theme selection handled by LanguagePicker component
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

  const addNotification = (msg: string) => {
    const id = Date.now();
    setNotifications(prev => [...prev, { id, msg }]);
    setTimeout(() => {
      setNotifications(prev => prev.filter(n => n.id !== id));
    }, 5000);
  };



  if (loading) return (
    <div className="min-h-screen bg-surface flex items-center justify-center">
      <div className="w-12 h-12 border-4 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
    </div>
  );

  // Intercept: if logged in but needs role, force role selection
  const showForceReset = isAuthenticated && user?.mustResetPassword;
  const showRoleSelection = isAuthenticated && user?.needsRole;
  const showAccountTypeSelection = isAuthenticated && user && !user.needsRole && !user.mustResetPassword
    && !user.accountType && user.role !== 'ADMIN' && user.role !== 'STAFF';

  return (
    <OnboardingProvider userId={user?.userId} userRole={user?.role ?? undefined}>
    <div className="min-h-screen bg-surface text-content font-sans selection:bg-yellow-500 selection:text-zinc-950">
      {isImpersonating && (
        <motion.div
          className="fixed inset-0 z-[9999] pointer-events-none"
          animate={{
            boxShadow: [
              'inset 0 0 60px rgba(234,179,8,0.35), inset 0 0 120px rgba(234,179,8,0.15), inset 0 0 200px rgba(234,179,8,0.06)',
              'inset 0 0 60px rgba(234,179,8,0.55), inset 0 0 120px rgba(234,179,8,0.28), inset 0 0 200px rgba(234,179,8,0.12)',
              'inset 0 0 60px rgba(234,179,8,0.35), inset 0 0 120px rgba(234,179,8,0.15), inset 0 0 200px rgba(234,179,8,0.06)',
            ],
          }}
          transition={{ duration: 3, repeat: Infinity, ease: 'easeInOut' }}
        />
      )}
      <LanguagePicker />
      <Header
        activeTab={activeTab}
        setActiveTab={setActiveTab}
        tournamentType={tournamentType}
        setTournamentType={setTournamentType}
      />

      <main className="max-w-7xl mx-auto px-4 py-4 md:py-12">
        <Suspense fallback={<PageSpinner />}>
        <AnimatePresence mode="wait">
          {/* Force role selection if needed */}
          {showForceReset ? (
            <motion.div key="force-reset" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
              <ForceResetPasswordPage onLogout={logout} />
            </motion.div>
          ) : showRoleSelection ? (
            <motion.div key="role-select" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
              <RoleSelectionPage />
            </motion.div>
          ) : showAccountTypeSelection ? (
            <motion.div key="account-type" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
              <AccountTypeSelection />
            </motion.div>
          ) : (
            <>
              {activeTab === 'home' && (
                <motion.div key="home" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                  <HomePage
                    players={players}
                    teams={teams}
                    publishedEvents={publishedEvents}
                    expandedCategories={expandedCategories}
                    toggleCategory={toggleCategory}
                    onPlayerClick={setSelectedPlayer}
                    onTeamClick={setSelectedTeam}
                    onRegister={(eventType) => {
                      setActiveTab('contact');
                    }}
                    onNavigate={(tab, eventId) => {
                      if (eventId) setPendingEventId(eventId);
                      setActiveTab(tab);
                    }}
                  />
                </motion.div>
              )}

              {activeTab === 'dashboard' && (
                <motion.div key="dashboard" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                  <DashboardPage onNavigate={(tab) => setActiveTab(tab)} />
                </motion.div>
              )}

              {activeTab === 'stats' && (
                <motion.div key="stats" initial={{ opacity: 0, x: -20 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0, x: 20 }}>
                  <LeaderboardPage
                    players={players}
                    teams={teams}
                    expandedCategories={expandedCategories}
                    toggleCategory={toggleCategory}
                    onPlayerClick={setSelectedPlayer}
                    onTeamClick={setSelectedTeam}
                  />
                </motion.div>
              )}

              {activeTab === 'standings' && (
                <motion.div key="standings" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                  <StandingsPage teams={teams} onTeamClick={setSelectedTeam} />
                </motion.div>
              )}



              {activeTab === 'register' && (
                <motion.div key="events" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                  <EventsPage preSelectedEventId={pendingEventId} />
                </motion.div>
              )}

              {activeTab === 'schedule' && (
                <motion.div key="schedule" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                  <SchedulePage games={games} tournamentType={tournamentType} />
                </motion.div>
              )}

              {activeTab === 'media' && (
                <motion.div key="media" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }}>
                  <MediaPage />
                </motion.div>
              )}

              {activeTab === 'contact' && (
                <motion.div key="contact" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                  <ContactPage publishedEvents={publishedEvents} />
                </motion.div>
              )}

              {activeTab === 'invite' && (
                <motion.div key="invite" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                  <InviteRedeemPage />
                </motion.div>
              )}

              {activeTab === 'live' && (
                <motion.div key="live" initial={{ opacity: 0, scale: 0.95 }} animate={{ opacity: 1, scale: 1 }} exit={{ opacity: 0, scale: 1.05 }}>
                  <LivePage games={games} tournamentType={tournamentType} />
                </motion.div>
              )}

              {activeTab === 'login' && (
                <motion.div key="login" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                  <LoginPage onSwitchToRegister={() => setActiveTab('signup')} onForgotPassword={() => setActiveTab('forgot-password')} />
                </motion.div>
              )}

              {activeTab === 'signup' && (
                <motion.div key="signup" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                  <RegisterPage onSwitchToLogin={() => setActiveTab('login')} />
                </motion.div>
              )}

              {activeTab === 'forgot-password' && (
                <motion.div key="forgot-password" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                  <ForgotPasswordPage onBack={() => setActiveTab('login')} />
                </motion.div>
              )}

              {activeTab === 'reset-password' && resetToken && (
                <motion.div key="reset-password" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                  <ResetPasswordPage token={resetToken} onBack={() => { setResetToken(null); setActiveTab('login'); }} />
                </motion.div>
              )}

              {activeTab === 'privacy' && (
                <motion.div key="privacy" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                  <PrivacyPage />
                </motion.div>
              )}

              {activeTab === 'terms' && (
                <motion.div key="terms" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                  <TermsPage />
                </motion.div>
              )}

              {activeTab === 'help' && (
                <motion.div key="help" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                  <HelpPage />
                </motion.div>
              )}

              {activeTab === 'rules' && (
                <motion.div key="rules" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                  <RulesPage />
                </motion.div>
              )}
            </>
          )}
        </AnimatePresence>
        </Suspense>
      </main>
      <Footer publishedEvents={publishedEvents} />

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

      {/* Notifications */}
      <div className="fixed top-24 right-6 z-[200] space-y-2">
        <AnimatePresence>
          {notifications.map(n => (
            <motion.div
              key={n.id}
              initial={{ opacity: 0, x: 50 }}
              animate={{ opacity: 1, x: 0 }}
              exit={{ opacity: 0, x: 50 }}
              className="bg-zinc-900 border border-yellow-500/50 px-6 py-4 rounded-2xl shadow-2xl flex items-center gap-3"
            >
              <div className="w-2 h-2 bg-yellow-500 rounded-full animate-pulse" />
              <p className="text-sm font-bold text-white">{n.msg}</p>
            </motion.div>
          ))}
        </AnimatePresence>
      </div>
      </div>
      <OnboardingOverlay />
    </OnboardingProvider>
  );
}

export default function App() {
  return (
    <ThemeProvider>
      <LanguageProvider>
        <AuthProvider>
          <AppContent />
        </AuthProvider>
      </LanguageProvider>
    </ThemeProvider>
  );
}
