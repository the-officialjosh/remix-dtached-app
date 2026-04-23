import {
  Trophy,
  Users,
  Calendar,
  Play,
  Image as ImageIcon,
  MessageSquare,
  Plus,
  Shield,
  type LucideIcon,
} from 'lucide-react';
import type { useFeatureFlags } from '../../lib/useFeatureFlags';

type FeatureFlags = ReturnType<typeof useFeatureFlags>;

export interface PrimaryNavItem {
  id: string;
  label: string;
  icon: LucideIcon;
  navFlag?: keyof FeatureFlags;
}

/**
 * Top-level header navigation. Items with `navFlag` are hidden when the
 * flag is off — used for pre-launch gating of Leaderboard / Standings /
 * Schedule / Media / Livestream / Events. Rules and Contact are always
 * visible.
 *
 * `buildNavItems` is a factory so the caller supplies its own `t()` and
 * current flags — this keeps the config a pure data structure without
 * forcing the module into React or context coupling.
 */
export function buildNavItems(
  t: (key: string) => string,
  flags: FeatureFlags,
): PrimaryNavItem[] {
  const all: PrimaryNavItem[] = [
    { id: 'stats', label: t('nav.leaderboard'), icon: Trophy, navFlag: 'navLeaderboard' },
    { id: 'standings', label: t('nav.standings'), icon: Users, navFlag: 'navStandings' },
    { id: 'schedule', label: t('nav.schedule'), icon: Calendar, navFlag: 'navSchedule' },
    { id: 'media', label: t('nav.media'), icon: ImageIcon, navFlag: 'navMedia' },
    { id: 'live', label: t('nav.livestream'), icon: Play, navFlag: 'navLivestream' },
    { id: 'register', label: t('nav.events'), icon: Plus, navFlag: 'navEvents' },
    { id: 'rules', label: t('nav.rules'), icon: Shield },
    { id: 'contact', label: t('nav.contact'), icon: MessageSquare },
  ];
  return all.filter(item => !item.navFlag || flags[item.navFlag]);
}
