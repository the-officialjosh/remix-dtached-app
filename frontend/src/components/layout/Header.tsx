import React, { useState, useRef, useEffect } from 'react';
import {
  Trophy,
  Users,
  Calendar,
  Play,
  Image as ImageIcon,
  MessageSquare,
  Settings,
  Plus,
  Star,
  LogIn,
  UserPlus,
  LogOut,
  UserCircle,
  LayoutDashboard,
  ChevronDown,
  Menu,
  X,
  Sun,
  Moon,
  ShoppingBag,
  ExternalLink,
  Shield,
} from 'lucide-react';
import { cn, formatRole } from '../../lib/utils';
import { useLanguage } from '../../lib/LanguageContext';
import { useAuth } from '../../lib/AuthContext';
import { useFeatureFlags } from '../../lib/useFeatureFlags';
import NotificationBell from './NotificationBell';
import { AnimatePresence, motion } from 'motion/react';
import { useTheme } from '../../lib/ThemeContext';

interface HeaderProps {
  activeTab: string;
  setActiveTab: (tab: string) => void;
  tournamentType: '7v7' | 'Flag';
  setTournamentType: (type: '7v7' | 'Flag') => void;
}

export default function Header({ activeTab, setActiveTab, tournamentType, setTournamentType }: HeaderProps) {
  const { t } = useLanguage();
  const { user, isAuthenticated, isAdmin, isCoach, isImpersonating, exitImpersonation, logout } = useAuth();
  const flags = useFeatureFlags();
  const { theme, toggleTheme, isDark } = useTheme();
  const [dropdownOpen, setDropdownOpen] = useState(false);
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const dropdownRef = useRef<HTMLDivElement>(null);

  // Close dropdown on outside click
  useEffect(() => {
    const handler = (e: MouseEvent) => {
      if (dropdownRef.current && !dropdownRef.current.contains(e.target as Node)) {
        setDropdownOpen(false);
      }
    };
    document.addEventListener('mousedown', handler);
    return () => document.removeEventListener('mousedown', handler);
  }, []);

  // Close mobile menu when tab changes
  useEffect(() => {
    setMobileMenuOpen(false);
  }, [activeTab]);

  // Prevent body scroll when mobile menu is open
  useEffect(() => {
    if (mobileMenuOpen) {
      document.body.style.overflow = 'hidden';
    } else {
      document.body.style.overflow = '';
    }
    return () => { document.body.style.overflow = ''; };
  }, [mobileMenuOpen]);

  const allNavItems = [
    {id: 'stats', label: t('nav.leaderboard'), icon: Trophy, navFlag: 'navLeaderboard' as keyof typeof flags},
    {id: 'standings', label: t('nav.standings'), icon: Users, navFlag: 'navStandings' as keyof typeof flags},
    {id: 'schedule', label: t('nav.schedule'), icon: Calendar, navFlag: 'navSchedule' as keyof typeof flags},
    {id: 'media', label: t('nav.media'), icon: ImageIcon, navFlag: 'navMedia' as keyof typeof flags},
    {id: 'live', label: t('nav.livestream'), icon: Play, navFlag: 'navLivestream' as keyof typeof flags},
    {id: 'register', label: t('nav.events'), icon: Plus, navFlag: 'navEvents' as keyof typeof flags},
    {id: 'rules', label: t('nav.rules'), icon: Shield},
    {id: 'contact', label: t('nav.contact'), icon: MessageSquare},
  ];

  const navItems = allNavItems.filter(item => !('navFlag' in item) || flags[item.navFlag!]);

  const handleDropdownNav = (tab: string) => {
    setActiveTab(tab);
    setDropdownOpen(false);
  };

  const handleMobileNav = (tab: string) => {
    setActiveTab(tab);
    setMobileMenuOpen(false);
  };

  return (
    <>
      <header className="sticky top-0 z-50 bg-surface-header backdrop-blur-xl border-b border-edge-subtle">
        <div className="w-full px-4 md:px-8 py-3 md:py-4 grid grid-cols-[auto_1fr_auto] items-center gap-4 md:gap-6">
          {/* Left: Logo */}
          <div className="flex items-center cursor-pointer" onClick={() => setActiveTab('home')}>
            <img src="/logo.png" alt="Dtached Logo" className="w-[110px] md:w-[150px] h-auto" />
          </div>

          {/* Center: Nav links (desktop only) */}
          <nav className="hidden md:flex items-center justify-center gap-6">
            {navItems.map((tab) => (
              <button
                key={tab.id}
                onClick={() => setActiveTab(tab.id as string)}
                className={cn(
                  "flex items-center gap-2 text-sm font-bold transition-all hover:text-white",
                  activeTab === tab.id ? "text-yellow-500" : "text-zinc-500"
                )}
              >
                <tab.icon className="w-4 h-4" />
                {tab.label}
              </button>
            ))}
            <a
              href="https://dtachedsports.com"
              target="_blank"
              rel="noopener noreferrer"
              className="ml-3 flex items-center gap-1.5 px-3 py-1.5 text-sm font-bold text-content-muted hover:text-yellow-500 transition-all"
            >
              {t('nav.store')}
              <ExternalLink className="w-3 h-3 opacity-50" />
            </a>
          </nav>

          {/* Center spacer on mobile */}
          <div className="md:hidden" />

          {/* Right: Tournament toggle (desktop) + Auth + Hamburger */}
          <div className="flex items-center gap-3 md:gap-4">
            {/* Tournament type toggle — desktop only */}
            {flags.tournamentToggle && (
            <div className="hidden md:flex bg-zinc-900 p-1 rounded-full border border-zinc-800">
              <button 
                onClick={() => setTournamentType('7v7')}
                className={cn(
                  "px-4 py-1.5 rounded-full text-[10px] font-black uppercase tracking-widest transition-all",
                  tournamentType === '7v7' ? "bg-yellow-500 text-black shadow-lg" : "text-zinc-500 hover:text-zinc-300"
                )}
              >
                {t('header.7v7')}
              </button>
              <button 
                onClick={() => setTournamentType('Flag')}
                className={cn(
                  "px-4 py-1.5 rounded-full text-[10px] font-black uppercase tracking-widest transition-all",
                  tournamentType === 'Flag' ? "bg-yellow-500 text-black shadow-lg" : "text-zinc-500 hover:text-zinc-300"
                )}
              >
                {t('header.flag')}
              </button>
            </div>
            )}



            {/* Auth — desktop */}
            {isAuthenticated ? (
              <div className="relative hidden md:block" ref={dropdownRef}>
                <button
                  onClick={() => setDropdownOpen(!dropdownOpen)}
                  className="flex items-center gap-2 px-3 py-2 bg-zinc-900 border border-zinc-800 rounded-full hover:border-zinc-600 transition-all"
                >
                  {/* Avatar */}
                  <div className="w-8 h-8 rounded-full bg-yellow-500/10 border border-yellow-500/30 flex items-center justify-center overflow-hidden">
                    {user?.photoUrl ? (
                      <img src={user.photoUrl} alt="Avatar" className="w-full h-full object-cover" />
                    ) : (
                      <span className="text-xs font-black text-yellow-500">
                        {user?.firstName?.[0]}{user?.lastName?.[0]}
                      </span>
                    )}
                  </div>
                  <div className="hidden sm:flex flex-col items-start">
                    <span className="text-xs font-bold text-white leading-tight">{user?.firstName}</span>
                    <span className="text-[9px] text-zinc-500 uppercase tracking-wider leading-tight">{formatRole(user?.role)}</span>
                  </div>
                  <ChevronDown className={cn("w-3 h-3 text-zinc-500 transition-transform", dropdownOpen && "rotate-180")} />
                </button>

                {/* Dropdown menu */}
                {dropdownOpen && (
                  <div className="absolute right-0 top-full mt-2 w-56 bg-zinc-900 border border-zinc-800 rounded-2xl shadow-2xl overflow-hidden py-2 z-[100]">
                    {/* User info header */}
                    <div className="px-4 py-3 border-b border-zinc-800">
                      <p className="text-sm font-bold text-white">{user?.firstName} {user?.lastName}</p>
                      <p className="text-xs text-zinc-500 mt-0.5">{user?.email}</p>
                      <span className="inline-block mt-2 px-2 py-0.5 bg-yellow-500/10 text-yellow-500 text-[9px] font-black uppercase tracking-widest rounded-full border border-yellow-500/20">
                        {formatRole(user?.role)}
                      </span>
                    </div>

                    {/* Menu items */}
                    <div className="py-1">
                      <button
                        onClick={() => handleDropdownNav('dashboard')}
                        className="w-full flex items-center gap-3 px-4 py-2.5 text-sm text-zinc-300 hover:bg-zinc-800 hover:text-white transition-all"
                      >
                        <LayoutDashboard className="w-4 h-4 text-zinc-500" />
                        {t('nav.dashboard')}
                      </button>
                      <button
                        onClick={() => {
                          setDropdownOpen(false);
                          window.location.href = '/dashboard?tab=settings';
                        }}
                        className="w-full flex items-center gap-3 px-4 py-2.5 text-sm text-zinc-300 hover:bg-zinc-800 hover:text-white transition-all"
                      >
                        <Settings className="w-4 h-4 text-zinc-500" />
                        {t('nav.settings')}
                      </button>
                    </div>

                    <div className="border-t border-zinc-800 py-1">
                      <button
                        onClick={() => {
                          if (isImpersonating) {
                            exitImpersonation();
                            setDropdownOpen(false);
                            setActiveTab('dashboard');
                          } else {
                            logout();
                            setDropdownOpen(false);
                            setActiveTab('home');
                          }
                        }}
                        className={cn(
                          "w-full flex items-center gap-3 px-4 py-2.5 text-sm transition-all",
                          isImpersonating
                            ? "text-yellow-500 hover:bg-yellow-500/10"
                            : "text-red-400 hover:bg-red-500/10"
                        )}
                      >
                        <LogOut className="w-4 h-4" />
                        {isImpersonating ? t('nav.exit_impersonation') : t('nav.sign_out')}
                      </button>
                    </div>
                  </div>
                )}
              </div>
            ) : (
              <div className="hidden md:flex items-center gap-2">
                <button
                  onClick={() => setActiveTab('login')}
                  className="flex items-center gap-2 px-4 py-2 border border-zinc-700 text-white rounded-full text-xs font-black uppercase tracking-widest hover:border-zinc-500 hover:bg-zinc-900 transition-all"
                >
                  <LogIn className="w-3 h-3" />
                  {t('nav.log_in')}
                </button>
                <button
                  onClick={() => setActiveTab('signup')}
                  className="flex items-center gap-2 px-4 py-2 bg-yellow-500 text-black rounded-full text-xs font-black uppercase tracking-widest hover:bg-yellow-400 transition-all"
                >
                  <UserPlus className="w-3 h-3" />
                  {t('nav.sign_up')}
                </button>
              </div>
            )}

            {/* Hamburger — mobile only */}
            <button
              onClick={() => setMobileMenuOpen(!mobileMenuOpen)}
              className="md:hidden p-2 rounded-xl text-zinc-400 hover:text-white transition-colors"
              aria-label="Toggle menu"
            >
              {mobileMenuOpen ? <X className="w-6 h-6" /> : <Menu className="w-6 h-6" />}
            </button>
          </div>
        </div>
      </header>

      {/* ══════ Mobile Full-Screen Menu ══════ */}
      <AnimatePresence>
        {mobileMenuOpen && (
          <motion.div
            initial={{ opacity: 0, y: -10 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -10 }}
            transition={{ duration: 0.2 }}
            className="fixed inset-0 top-[56px] z-40 bg-black/95 backdrop-blur-xl md:hidden overflow-y-auto"
          >
            <div className="px-6 py-8 space-y-2">
              {/* Nav items */}
              {navItems.map((tab) => (
                <button
                  key={tab.id}
                  onClick={() => handleMobileNav(tab.id)}
                  className={cn(
                    "w-full flex items-center gap-4 px-4 py-4 rounded-2xl text-left transition-all",
                    activeTab === tab.id
                      ? "bg-yellow-500/10 text-yellow-500"
                      : "text-zinc-300 hover:bg-zinc-900"
                  )}
                >
                  <tab.icon className="w-5 h-5" />
                  <span className="text-base font-bold">{tab.label}</span>
                </button>
              ))}

              {/* Store link */}
              <a
                href="https://dtachedsports.com"
                target="_blank"
                rel="noopener noreferrer"
                onClick={() => setMobileMenuOpen(false)}
                className="w-full flex items-center gap-4 px-4 py-4 rounded-2xl text-yellow-500 hover:bg-yellow-500/10 transition-all"
              >
                <ShoppingBag className="w-5 h-5" />
                <span className="text-base font-bold">{t('nav.dtached_store')}</span>
                <ExternalLink className="w-3.5 h-3.5 opacity-50 ml-auto" />
              </a>

              {/* Divider */}
              <div className="h-px bg-zinc-800 my-4" />

              {/* Tournament toggle */}
              {flags.tournamentToggle && (
              <>
              <div className="px-4 py-3">
                <p className="text-[10px] font-black text-zinc-500 uppercase tracking-widest mb-3">{t('nav.tournament')}</p>
                <div className="flex bg-zinc-900 p-1 rounded-full border border-zinc-800">
                  <button
                    onClick={() => setTournamentType('7v7')}
                    className={cn(
                      "flex-1 py-2.5 rounded-full text-xs font-black uppercase tracking-widest transition-all text-center",
                      tournamentType === '7v7' ? "bg-yellow-500 text-black shadow-lg" : "text-zinc-500"
                    )}
                  >
                    {t('header.7v7')}
                  </button>
                  <button
                    onClick={() => setTournamentType('Flag')}
                    className={cn(
                      "flex-1 py-2.5 rounded-full text-xs font-black uppercase tracking-widest transition-all text-center",
                      tournamentType === 'Flag' ? "bg-yellow-500 text-black shadow-lg" : "text-zinc-500"
                    )}
                  >
                    {t('header.flag')}
                  </button>
                </div>
              </div>

              {/* Divider */}
              <div className="h-px bg-zinc-800 my-4" />
              </>
              )}

              {/* Auth section */}
              {isAuthenticated ? (
                <div className="space-y-2">
                  {/* User info */}
                  <div className="px-4 py-3 bg-zinc-900/50 rounded-2xl border border-zinc-800">
                    <div className="flex items-center gap-3">
                      <div className="w-10 h-10 rounded-full bg-yellow-500/10 border border-yellow-500/30 flex items-center justify-center overflow-hidden">
                        {user?.photoUrl ? (
                          <img src={user.photoUrl} alt="Avatar" className="w-full h-full object-cover" />
                        ) : (
                          <span className="text-sm font-black text-yellow-500">
                            {user?.firstName?.[0]}{user?.lastName?.[0]}
                          </span>
                        )}
                      </div>
                      <div>
                        <p className="text-sm font-bold text-white">{user?.firstName} {user?.lastName}</p>
                        <span className="text-[9px] text-yellow-500 uppercase tracking-widest font-black">
                          {formatRole(user?.role)}
                        </span>
                      </div>
                    </div>
                  </div>

                  <button
                    onClick={() => handleMobileNav('dashboard')}
                    className={cn(
                      "w-full flex items-center gap-4 px-4 py-4 rounded-2xl text-left transition-all",
                      activeTab === 'dashboard'
                        ? "bg-yellow-500/10 text-yellow-500"
                        : "text-zinc-300 hover:bg-zinc-900"
                    )}
                  >
                    <LayoutDashboard className="w-5 h-5" />
                    <span className="text-base font-bold">{t('nav.dashboard')}</span>
                  </button>

                  <button
                    onClick={() => {
                      if (isImpersonating) {
                        exitImpersonation();
                        setMobileMenuOpen(false);
                        setActiveTab('dashboard');
                      } else {
                        logout();
                        setMobileMenuOpen(false);
                        setActiveTab('home');
                      }
                    }}
                    className={cn(
                      "w-full flex items-center gap-4 px-4 py-4 rounded-2xl text-left transition-all",
                      isImpersonating
                        ? "text-yellow-500 hover:bg-yellow-500/10"
                        : "text-red-400 hover:bg-red-500/10"
                    )}
                  >
                    <LogOut className="w-5 h-5" />
                    <span className="text-base font-bold">
                      {isImpersonating ? t('nav.exit_impersonation') : t('nav.sign_out')}
                    </span>
                  </button>
                </div>
              ) : (
                <div className="space-y-2">
                  <button
                    onClick={() => handleMobileNav('login')}
                    className="w-full flex items-center justify-center gap-3 px-4 py-4 border-2 border-zinc-700 text-white rounded-2xl font-black uppercase tracking-widest text-sm hover:border-zinc-500 transition-all"
                  >
                    <LogIn className="w-5 h-5" />
                    {t('nav.log_in')}
                  </button>
                  <button
                    onClick={() => handleMobileNav('signup')}
                    className="w-full flex items-center justify-center gap-3 px-4 py-4 bg-yellow-500 text-black rounded-2xl font-black uppercase tracking-widest text-sm hover:bg-yellow-400 transition-all"
                  >
                    <UserPlus className="w-5 h-5" />
                    {t('nav.sign_up')}
                  </button>
                </div>
              )}
            </div>
          </motion.div>
        )}
      </AnimatePresence>
    </>
  );
}
