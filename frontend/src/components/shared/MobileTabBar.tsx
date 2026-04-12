import React, { useState } from 'react';
import { MoreHorizontal, X, type LucideIcon } from 'lucide-react';
import { cn } from '../../lib/utils';
import { AnimatePresence, motion } from 'motion/react';

interface TabItem {
  key: string;
  label: string;
  icon: LucideIcon;
  badge?: number;
}

interface MobileTabBarProps {
  tabs: TabItem[];
  activeTab: string;
  onTabChange: (key: string) => void;
  moreItems?: TabItem[];
  moreLabel?: string;
  /** When true, show on all breakpoints (not just mobile). Default: false (lg:hidden). */
  alwaysShow?: boolean;
}

export default function MobileTabBar({
  tabs,
  activeTab,
  onTabChange,
  moreItems,
  moreLabel = 'More',
  alwaysShow = false,
}: MobileTabBarProps) {
  const [sheetOpen, setSheetOpen] = useState(false);

  const handleTab = (key: string) => {
    onTabChange(key);
  };

  const handleMore = () => {
    setSheetOpen(true);
  };

  const handleSheetItem = (key: string) => {
    onTabChange(key);
    setSheetOpen(false);
  };

  const isMoreActive = moreItems?.some(item => item.key === activeTab);

  return (
    <>
      {/* Bottom Tab Bar */}
      <nav className={cn(
        "fixed bottom-0 left-0 right-0 z-30 bg-zinc-950/95 backdrop-blur-xl border-t border-zinc-800/50 pb-[env(safe-area-inset-bottom)]",
        !alwaysShow && "lg:hidden"
      )}>
        <div className="flex items-stretch">
          {tabs.map((tab) => {
            const active = activeTab === tab.key;
            return (
              <button
                key={tab.key}
                data-tour={`mobile-tab-${tab.key}`}
                onClick={() => handleTab(tab.key)}
                className={cn(
                  "flex-1 flex flex-col items-center gap-0.5 py-2 pt-2.5 transition-colors relative",
                  active ? "text-yellow-500" : "text-zinc-500"
                )}
              >
                {/* Active indicator dot */}
                {active && (
                  <div className="absolute top-0 left-1/2 -translate-x-1/2 w-5 h-0.5 bg-yellow-500 rounded-full" />
                )}
                <tab.icon className="w-5 h-5" />
                <span className="text-[9px] font-bold uppercase tracking-wider leading-tight">{tab.label}</span>
                {tab.badge && tab.badge > 0 && (
                  <span className="absolute top-1.5 right-1/2 translate-x-3 min-w-[14px] h-[14px] flex items-center justify-center bg-red-500 text-white text-[8px] font-black rounded-full px-1">
                    {tab.badge}
                  </span>
                )}
              </button>
            );
          })}

          {/* More button (if overflow items exist) */}
          {moreItems && moreItems.length > 0 && (
            <button
              onClick={handleMore}
              data-tour="mobile-tab-more"
              className={cn(
                "flex-1 flex flex-col items-center gap-0.5 py-2 pt-2.5 transition-colors relative",
                isMoreActive ? "text-yellow-500" : "text-zinc-500"
              )}
            >
              {isMoreActive && (
                <div className="absolute top-0 left-1/2 -translate-x-1/2 w-5 h-0.5 bg-yellow-500 rounded-full" />
              )}
              <MoreHorizontal className="w-5 h-5" />
              <span className="text-[9px] font-bold uppercase tracking-wider leading-tight">{moreLabel}</span>
            </button>
          )}
        </div>
      </nav>

      {/* More Bottom Sheet */}
      <AnimatePresence>
        {sheetOpen && (
          <>
            {/* Backdrop */}
            <motion.div
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              className="lg:hidden fixed inset-0 z-40 bg-black/60"
              onClick={() => setSheetOpen(false)}
            />
            {/* Sheet */}
            <motion.div
              initial={{ y: '100%' }}
              animate={{ y: 0 }}
              exit={{ y: '100%' }}
              transition={{ type: 'spring', damping: 25, stiffness: 300 }}
              className="lg:hidden fixed bottom-0 left-0 right-0 z-50 bg-zinc-900 border-t border-zinc-800 rounded-t-3xl pb-[env(safe-area-inset-bottom)]"
            >
              {/* Handle */}
              <div className="flex justify-center pt-3 pb-2">
                <div className="w-10 h-1 bg-zinc-700 rounded-full" />
              </div>

              {/* Close button */}
              <div className="flex items-center justify-between px-5 pb-3">
                <p className="text-xs font-black text-zinc-500 uppercase tracking-widest">{moreLabel}</p>
                <button onClick={() => setSheetOpen(false)} className="w-8 h-8 flex items-center justify-center rounded-lg bg-zinc-800 text-zinc-400 hover:text-white">
                  <X className="w-4 h-4" />
                </button>
              </div>

              {/* Items */}
              <div className="px-3 pb-4 space-y-0.5 max-h-[50vh] overflow-y-auto">
                {moreItems?.map((item) => {
                  const active = activeTab === item.key;
                  return (
                    <button
                      key={item.key}
                      onClick={() => handleSheetItem(item.key)}
                      className={cn(
                        "w-full flex items-center gap-3 px-4 py-3.5 rounded-2xl text-sm font-bold transition-all",
                        active
                          ? "bg-yellow-500/10 text-yellow-500"
                          : "text-zinc-300 hover:bg-zinc-800"
                      )}
                    >
                      <item.icon className="w-5 h-5 shrink-0" />
                      <span className="flex-1 text-left">{item.label}</span>
                      {item.badge && item.badge > 0 && (
                        <span className="px-2 py-0.5 bg-red-500/20 text-red-400 text-[10px] font-black rounded-full">
                          {item.badge}
                        </span>
                      )}
                    </button>
                  );
                })}
              </div>
            </motion.div>
          </>
        )}
      </AnimatePresence>
    </>
  );
}
