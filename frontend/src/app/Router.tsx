import React, { Suspense } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { useAuth } from '../lib/AuthContext';
import type { Player, TeamStandings, Game, TournamentEvent } from '../types';

// --- Critical-path pages (eager) ---
import HomePage from '../components/pages/HomePage';
import LeaderboardPage from '../components/pages/LeaderboardPage';
import StandingsPage from '../components/pages/StandingsPage';
import SchedulePage from '../components/pages/SchedulePage';
import LivePage from '../components/pages/LivePage';
import LoginPage from '../components/pages/LoginPage';
import ForgotPasswordPage from '../components/pages/ForgotPasswordPage';
import ResetPasswordPage from '../components/pages/ResetPasswordPage';
import ForceResetPasswordPage from '../components/pages/ForceResetPasswordPage';
import AccountTypeSelection from '../components/pages/AccountTypeSelection';
import CoachApplicationPendingPage from '../components/pages/CoachApplicationPendingPage';

// --- Heavy / role-gated pages (lazy) ---
const AdminPage = React.lazy(() => import('../components/pages/AdminPage'));
const DashboardPage = React.lazy(() => import('../components/pages/DashboardPage'));
const EventsPage = React.lazy(() => import('../components/pages/EventsPage'));
const ContactPage = React.lazy(() => import('../components/pages/ContactPage'));
const MediaPage = React.lazy(() => import('../components/pages/MediaPage'));
const RegisterPage = React.lazy(() => import('../components/pages/RegisterPage'));
const InviteRedeemPage = React.lazy(() => import('../components/pages/InviteRedeemPage'));
const PrivacyPage = React.lazy(() => import('../components/pages/PrivacyPage'));
const TermsPage = React.lazy(() => import('../components/pages/TermsPage'));
const HelpPage = React.lazy(() => import('../components/pages/HelpPage'));
const RulesPage = React.lazy(() => import('../components/pages/RulesPage'));

// --- Public slug-routed pages (Wave-2 D.1/D.2/D.3) ---
const PublicEventPage = React.lazy(() => import('../components/pages/PublicEventPage'));
const PublicEventRecapPage = React.lazy(() => import('../components/pages/PublicEventRecapPage'));
const PublicTeamPage = React.lazy(() => import('../components/pages/PublicTeamPage'));
const PublicPlayerPage = React.lazy(() => import('../components/pages/PublicPlayerPage'));

// --- Staff live-scoring portal (Wave-2 C.1 / #737) ---
const StaffScorePage = React.lazy(() => import('../components/pages/StaffScorePage'));

// --- Game detail pages (Wave-3 A.7 / #729) ---
const GameDetailPage = React.lazy(() => import('../components/pages/GameDetailPage'));
const AdminGameDetailPage = React.lazy(() => import('../components/pages/AdminGameDetailPage'));

// --- Admin game-management page (Wave-3 A.9 / #731) ---
const AdminGameSchedulePage = React.lazy(() => import('../components/pages/AdminGameSchedulePage'));

// --- Page loading spinner ---
const PageSpinner = () => (
  <div className="flex items-center justify-center py-32">
    <div className="w-10 h-10 border-4 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
  </div>
);

interface RouterProps {
  activeTab: string;
  setActiveTab: (tab: string) => void;
  publicSlug: string | null;
  players: Player[];
  teams: TeamStandings[];
  games: Game[];
  publishedEvents: TournamentEvent[];
  expandedCategories: Record<string, boolean>;
  toggleCategory: (key: string) => void;
  selectedPlayer: Player | null;
  setSelectedPlayer: (player: Player | null) => void;
  selectedTeam: TeamStandings | null;
  setSelectedTeam: (team: TeamStandings | null) => void;
  pendingEventId: number | null;
  setPendingEventId: (id: number | null) => void;
  resetToken: string | null;
  setResetToken: (token: string | null) => void;
  tournamentType: '7v7' | 'Flag';
}

/**
 * Page-switching logic based on user auth state and active tab.
 * Handles auth-gating intercepts (force reset, role selection, account type).
 */
export default function Router({
  activeTab,
  setActiveTab,
  publicSlug,
  players,
  teams,
  games,
  publishedEvents,
  expandedCategories,
  toggleCategory,
  selectedPlayer,
  setSelectedPlayer,
  selectedTeam,
  setSelectedTeam,
  pendingEventId,
  setPendingEventId,
  resetToken,
  setResetToken,
  tournamentType,
}: RouterProps) {
  const { isAuthenticated, user, logout } = useAuth();

  // Intercept: if logged in but needs role, force role selection
  const showForceReset = isAuthenticated && user?.mustResetPassword;
  // First onboarding gate for non-admin/staff users: choose Player or Coach (#964).
  // Account type is the entry point — it drives role selection — so it takes
  // priority over any role check. (The old auto-PLAYER role page is gone.)
  const showAccountTypeSelection = isAuthenticated && user && !user.mustResetPassword
    && !user.accountType && user.role !== 'ADMIN' && user.role !== 'STAFF';
  // Coach applicants wait here until an admin approves: account type chosen but no
  // role granted yet. Players never reach this (their role is granted immediately).
  const showCoachPending = isAuthenticated && user && !user.mustResetPassword
    && user.accountType === 'COACH' && user.needsRole
    && user.role !== 'ADMIN' && user.role !== 'STAFF';

  return (
    <Suspense fallback={<PageSpinner />}>
      <AnimatePresence mode="wait">
        {/* Force role selection if needed */}
        {showForceReset ? (
          <motion.div key="force-reset" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
            <ForceResetPasswordPage onLogout={logout} />
          </motion.div>
        ) : showAccountTypeSelection ? (
          <motion.div key="account-type" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
            <AccountTypeSelection />
          </motion.div>
        ) : showCoachPending ? (
          <motion.div key="coach-pending" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
            <CoachApplicationPendingPage />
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
                  onRegister={(_eventType) => {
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
                <StandingsPage
                  onTeamClick={(teamId: number) => {
                    const match = teams.find((t) => t.id === teamId);
                    if (match) setSelectedTeam(match);
                  }}
                />
              </motion.div>
            )}

            {activeTab === 'register' && (
              <motion.div key="events" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                <EventsPage preSelectedEventId={pendingEventId} />
              </motion.div>
            )}

            {activeTab === 'schedule' && (
              <motion.div key="schedule" initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                <SchedulePage games={games} tournamentType={tournamentType} publishedEvents={publishedEvents} />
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
                <InviteRedeemPage onLogin={() => setActiveTab('login')} />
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

            {(activeTab === 'forgot-password' || (activeTab === 'reset-password' && !resetToken)) && (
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

            {activeTab === 'public-event' && publicSlug && (
              <motion.div key={`public-event-${publicSlug}`} initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                <PublicEventPage slug={publicSlug} />
              </motion.div>
            )}

            {activeTab === 'public-event-recap' && publicSlug && (
              <motion.div key={`public-event-recap-${publicSlug}`} initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                <PublicEventRecapPage slug={publicSlug} />
              </motion.div>
            )}

            {activeTab === 'public-team' && publicSlug && (
              <motion.div key={`public-team-${publicSlug}`} initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                <PublicTeamPage slug={publicSlug} />
              </motion.div>
            )}

            {activeTab === 'public-player' && publicSlug && (
              <motion.div key={`public-player-${publicSlug}`} initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                <PublicPlayerPage slug={publicSlug} />
              </motion.div>
            )}

            {activeTab === 'staff-score' && publicSlug && (
              <motion.div key={`staff-score-${publicSlug}`} initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                <StaffScorePage gameId={Number(publicSlug)} />
              </motion.div>
            )}

            {activeTab === 'game-detail' && publicSlug && (
              <motion.div key={`game-detail-${publicSlug}`} initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                <GameDetailPage gameId={Number(publicSlug)} />
              </motion.div>
            )}

            {activeTab === 'admin-game-detail' && publicSlug && (
              <motion.div key={`admin-game-detail-${publicSlug}`} initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                {user?.role === 'ADMIN' ? (
                  <AdminGameDetailPage gameId={Number(publicSlug)} />
                ) : (
                  <GameDetailPage gameId={Number(publicSlug)} />
                )}
              </motion.div>
            )}

            {activeTab === 'admin-game-schedule' && publicSlug && user?.role === 'ADMIN' && (
              <motion.div key={`admin-game-schedule-${publicSlug}`} initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -20 }}>
                <AdminGameSchedulePage eventId={Number(publicSlug)} />
              </motion.div>
            )}
          </>
        )}
      </AnimatePresence>
    </Suspense>
  );
}
