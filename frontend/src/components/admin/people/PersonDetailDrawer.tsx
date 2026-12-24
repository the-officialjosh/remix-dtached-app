import React, { useEffect, useState } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { X, UserCircle, Shield, User as UserIcon } from 'lucide-react';
import { TabBar } from '../../shared/TabBar';
import { AccountTab } from './tabs/AccountTab';
import { PlayerTab } from './tabs/PlayerTab';
import { useLanguage } from '../../../lib/LanguageContext';
import { useDrawerA11y } from '../../../lib/hooks/useDrawerA11y';
import type { AdminUser, AdminPlayer, TeamStandings } from '../../../types';

export type PersonTabKey = 'account' | 'player';

interface PersonDetailDrawerProps {
  user: AdminUser | null;
  player?: AdminPlayer | null;
  teams?: TeamStandings[];
  onClose: () => void;
  onUserChange: (updated: AdminUser) => void;
  onUserDeleted: () => void;
  onPlayerChange?: (updated: AdminPlayer) => void;
  onPlayerDeleted?: () => void;
  initialTab?: PersonTabKey;
}

const roleAvatarBg = (role?: string) => {
  switch (role) {
    case 'ADMIN': return 'bg-red-500/15 text-red-400';
    case 'STAFF': return 'bg-purple-500/15 text-purple-400';
    case 'COACH': return 'bg-yellow-500/15 text-yellow-500';
    case 'TEAM_MANAGER': return 'bg-orange-500/15 text-orange-400';
    case 'PLAYER': return 'bg-blue-500/15 text-blue-400';
    default: return 'bg-zinc-800 text-zinc-500';
  }
};

export function PersonDetailDrawer({
  user,
  player,
  teams = [],
  onClose,
  onUserChange,
  onUserDeleted,
  onPlayerChange,
  onPlayerDeleted,
  initialTab,
}: PersonDetailDrawerProps) {
  const { t } = useLanguage();
  const hasPlayer = !!player;
  const [activeTab, setActiveTab] = useState<PersonTabKey>(initialTab ?? (hasPlayer ? 'player' : 'account'));
  const avatarSrc = user?.photoUrl || player?.photoUrl || null;
  const [avatarBroken, setAvatarBroken] = useState(false);
  useEffect(() => { setAvatarBroken(false); }, [avatarSrc]);

  useEffect(() => {
    if (!hasPlayer && activeTab === 'player') setActiveTab('account');
  }, [hasPlayer, activeTab]);

  const userId = user?.id;
  useEffect(() => {
    if (userId !== undefined && initialTab) setActiveTab(initialTab);
  }, [userId, initialTab]);

  // a11y: focus trap, focus restore, ESC-to-close (#889).
  const drawerRef = useDrawerA11y<HTMLElement>({ open: !!user, onClose });

  const tabs = [
    { key: 'account' as const, label: t('admin.people.drawer.account'), icon: Shield },
    ...(hasPlayer ? [{ key: 'player' as const, label: t('admin.people.drawer.player'), icon: UserIcon }] : []),
  ];

  return (
    <AnimatePresence>
      {user && (
        <>
          {/* Backdrop */}
          <motion.button
            type="button"
            onClick={onClose}
            aria-label={t('admin.people.drawer.close')}
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            className="fixed inset-0 bg-black/60 z-40"
          />
          {/* Drawer panel */}
          <motion.aside
            ref={drawerRef}
            role="dialog"
            aria-modal="true"
            aria-label={t('admin.people.drawer.title')}
            initial={{ x: '100%' }}
            animate={{ x: 0 }}
            exit={{ x: '100%' }}
            transition={{ type: 'tween', duration: 0.25, ease: [0.4, 0, 0.2, 1] }}
            className="fixed top-0 right-0 bottom-0 z-50 w-full max-w-2xl bg-zinc-950 border-l border-zinc-800/50 shadow-2xl overflow-y-auto"
          >
            {/* Header */}
            <div className="sticky top-0 z-10 bg-zinc-950/95 backdrop-blur border-b border-zinc-800/40 px-6 py-4">
              <div className="flex items-center justify-between gap-3 mb-4">
                <div className="flex items-center gap-3">
                  {avatarSrc && !avatarBroken ? (
                    <img
                      src={avatarSrc}
                      alt={`${user.firstName ?? ''} ${user.lastName ?? ''}`.trim()}
                      loading="lazy"
                      onError={() => setAvatarBroken(true)}
                      className="w-10 h-10 rounded-xl object-cover bg-zinc-900"
                    />
                  ) : (
                    <div className={`w-10 h-10 rounded-xl flex items-center justify-center ${roleAvatarBg(user.role)}`}>
                      <UserCircle className="w-5 h-5" />
                    </div>
                  )}
                  <div>
                    <h4 className="text-base font-bold text-white">{user.firstName} {user.lastName}</h4>
                    <p className="text-xs text-zinc-500 mt-0.5">{user.email}</p>
                  </div>
                </div>
                <button
                  onClick={onClose}
                  aria-label={t('admin.people.drawer.close')}
                  className="p-2 text-zinc-500 hover:text-white hover:bg-zinc-800 rounded-xl transition-all"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>
              <TabBar
                tabs={tabs}
                active={activeTab}
                onChange={k => setActiveTab(k as PersonTabKey)}
                variant="underline"
                layoutId="person-drawer-tab"
              />
            </div>

            {/* Body */}
            <div className="px-6 py-5">
              {activeTab === 'account' && (
                <AccountTab
                  user={user}
                  onUserChange={onUserChange}
                  onUserDeleted={onUserDeleted}
                />
              )}
              {activeTab === 'player' && hasPlayer && player && (
                <PlayerTab
                  player={player}
                  teams={teams}
                  onPlayerChange={onPlayerChange ?? (() => {})}
                  onPlayerDeleted={onPlayerDeleted ?? (() => {})}
                />
              )}
            </div>
          </motion.aside>
        </>
      )}
    </AnimatePresence>
  );
}
