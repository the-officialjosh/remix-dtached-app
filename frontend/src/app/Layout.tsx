import React from 'react';
import { motion } from 'motion/react';
import { useAuth } from '../lib/AuthContext';
import Header from '../components/layout/Header';
import Footer from '../components/layout/Footer';
import LanguagePicker from '../components/layout/LanguagePicker';
import type { TournamentEvent } from '../types';

interface LayoutProps {
  children: React.ReactNode;
  activeTab: string;
  setActiveTab: (tab: string) => void;
  tournamentType: '7v7' | 'Flag';
  setTournamentType: (type: '7v7' | 'Flag') => void;
  publishedEvents: TournamentEvent[];
}

/**
 * Role-based layout: impersonation banner, header, main content area, footer.
 * Receives activeTab / setActiveTab / tournamentType from AppContent so the
 * Header can render navigation correctly.
 */
export default function Layout({
  children,
  activeTab,
  setActiveTab,
  tournamentType,
  setTournamentType,
  publishedEvents,
}: LayoutProps) {
  const { isImpersonating } = useAuth();

  return (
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
        {children}
      </main>

      <Footer publishedEvents={publishedEvents} />
    </div>
  );
}
