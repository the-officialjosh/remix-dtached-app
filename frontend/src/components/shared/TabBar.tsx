import { isPresent } from '../../lib/utils';
import type { LucideIcon } from 'lucide-react';
import { motion } from 'motion/react';

export interface TabItem {
  key: string;
  label: string;
  icon?: LucideIcon;
  badge?: number;
}

interface TabBarProps {
  tabs: TabItem[];
  active: string;
  onChange: (key: string) => void;
  variant?: 'pills' | 'underline';
  layoutId?: string;
  className?: string;
}

export function TabBar({
  tabs, active, onChange,
  variant = 'pills', layoutId = 'tab-indicator',
  className = '',
}: TabBarProps) {
  if (variant === 'underline') {
    return (
      <div className={`flex gap-1 border-b border-zinc-800 ${className}`}>
        {tabs.map(tab => {
          const isActive = active === tab.key;
          const Icon = tab.icon;
          return (
            <button
              key={tab.key}
              onClick={() => onChange(tab.key)}
              className={`relative px-4 py-2.5 text-xs font-bold uppercase tracking-wider transition-colors ${
                isActive ? 'text-white' : 'text-zinc-500 hover:text-zinc-300'
              }`}
            >
              <span className="flex items-center gap-1.5">
                {Icon && <Icon className="w-3.5 h-3.5" />}
                {tab.label}
                {isPresent(tab.badge) && tab.badge > 0 && (
                  <span className="ml-1 px-1.5 py-0.5 text-[9px] font-bold rounded-full bg-yellow-500/20 text-yellow-500">
                    {tab.badge}
                  </span>
                )}
              </span>
              {isActive && (
                <motion.div
                  layoutId={layoutId}
                  className="absolute bottom-0 left-0 right-0 h-0.5 bg-yellow-500"
                  transition={{ type: 'spring', stiffness: 500, damping: 30 }}
                />
              )}
            </button>
          );
        })}
      </div>
    );
  }

  // Default: pills variant
  return (
    <div className={`flex gap-1 p-1 bg-zinc-900/60 rounded-xl border border-zinc-800/50 overflow-x-auto ${className}`}>
      {tabs.map(tab => {
        const isActive = active === tab.key;
        const Icon = tab.icon;
        return (
          <button
            key={tab.key}
            onClick={() => onChange(tab.key)}
            className={`flex items-center gap-1.5 px-3 py-2 text-xs font-bold uppercase tracking-wider rounded-lg transition-all whitespace-nowrap ${
              isActive
                ? 'bg-yellow-500/10 text-yellow-500 border border-yellow-500/20'
                : 'text-zinc-500 hover:text-zinc-300 border border-transparent'
            }`}
          >
            {Icon && <Icon className="w-3.5 h-3.5" />}
            {tab.label}
            {isPresent(tab.badge) && tab.badge > 0 && (
              <span className={`ml-1 px-1.5 py-0.5 text-[9px] font-bold rounded-full ${
                isActive ? 'bg-yellow-500/20 text-yellow-500' : 'bg-zinc-800 text-zinc-400'
              }`}>
                {tab.badge}
              </span>
            )}
          </button>
        );
      })}
    </div>
  );
}
