import React from 'react';
import {
  Trophy,
  Users,
  Calendar,
  Play,
  Image as ImageIcon,
  Settings,
  Plus,
  LogIn,
  UserCircle,
} from 'lucide-react';
import { cn } from '../../lib/utils';
import { useAuth } from '../../lib/AuthContext';
import { useFeatureFlags } from '../../lib/useFeatureFlags';
import type { FeatureFlags } from '../../lib/useFeatureFlags';

interface MobileNavProps {
  activeTab: string;
  setActiveTab: (tab: any) => void;
}

export default function MobileNav({ activeTab, setActiveTab }: MobileNavProps) {
  const { isAuthenticated, isAdmin, isCoach } = useAuth();
  const flags = useFeatureFlags();

  const allTabs: { id: string; icon: any; flag?: keyof FeatureFlags }[] = [
    { id: 'stats', icon: Trophy, flag: 'leaderboard' },
    { id: 'standings', icon: Users, flag: 'standings' },
    { id: 'schedule', icon: Calendar, flag: 'schedule' },
    { id: 'media', icon: ImageIcon, flag: 'mediaGallery' },
    { id: 'live', icon: Play, flag: 'livestream' },
    { id: 'register', icon: Plus, flag: 'events' },
    // login as last item
    ...(isAuthenticated
      ? []
      : [{ id: 'login', icon: LogIn }]),
  ];

  const tabs = allTabs.filter(tab => !tab.flag || flags[tab.flag]);

  return (
    <nav className="md:hidden fixed bottom-0 left-0 right-0 z-50 bg-black/80 backdrop-blur-xl border-t border-zinc-800 px-4 h-20 flex items-center justify-around">
      {tabs.map((tab) => (
        <button
          key={tab.id}
          onClick={() => setActiveTab(tab.id as any)}
          className={cn(
            "p-3 rounded-xl transition-all",
            activeTab === tab.id ? "bg-yellow-500 text-black" : "text-zinc-500"
          )}
          aria-label={tab.id}
        >
          <tab.icon className="w-6 h-6" />
        </button>
      ))}
    </nav>
  );
}
