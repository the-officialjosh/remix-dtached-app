import React from 'react';
import { motion } from 'motion/react';
import { cn } from '../../lib/utils';
import { ArrowRight, type LucideIcon } from 'lucide-react';

/* ────────────────────────────────────────────
 * MetricCard — Premium stat card
 * ──────────────────────────────────────────── */
interface MetricCardProps {
  label: string;
  value: string | number;
  icon: LucideIcon;
  accentColor: string;       // e.g. 'blue', 'yellow', 'green', 'pink', 'cyan', 'purple', 'amber', 'red'
  onClick?: () => void;
  trend?: string;            // e.g. '+12%' or '↑ 3'
  subtitle?: string;
  delay?: number;
}

const ACCENT_MAP: Record<string, { bg: string; border: string; text: string; glow: string }> = {
  blue:   { bg: 'bg-blue-500/8',   border: 'border-blue-500/15',   text: 'text-blue-400',   glow: 'group-hover:shadow-blue-500/5' },
  yellow: { bg: 'bg-yellow-500/8', border: 'border-yellow-500/15', text: 'text-yellow-500', glow: 'group-hover:shadow-yellow-500/5' },
  green:  { bg: 'bg-green-500/8',  border: 'border-green-500/15',  text: 'text-green-400',  glow: 'group-hover:shadow-green-500/5' },
  pink:   { bg: 'bg-pink-500/8',   border: 'border-pink-500/15',   text: 'text-pink-400',   glow: 'group-hover:shadow-pink-500/5' },
  cyan:   { bg: 'bg-cyan-500/8',   border: 'border-cyan-500/15',   text: 'text-cyan-400',   glow: 'group-hover:shadow-cyan-500/5' },
  purple: { bg: 'bg-purple-500/8', border: 'border-purple-500/15', text: 'text-purple-400', glow: 'group-hover:shadow-purple-500/5' },
  amber:  { bg: 'bg-amber-500/8',  border: 'border-amber-500/15',  text: 'text-amber-400',  glow: 'group-hover:shadow-amber-500/5' },
  red:    { bg: 'bg-red-500/8',    border: 'border-red-500/15',    text: 'text-red-400',    glow: 'group-hover:shadow-red-500/5' },
};

export function MetricCard({ label, value, icon: Icon, accentColor, onClick, trend, subtitle, delay = 0 }: MetricCardProps) {
  const a = ACCENT_MAP[accentColor] || ACCENT_MAP.blue;

  return (
    <motion.button
      initial={{ opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ delay, duration: 0.35, ease: [0.25, 0.46, 0.45, 0.94] }}
      onClick={onClick}
      className={cn(
        "group relative rounded-2xl border p-5 text-left transition-all duration-200",
        a.bg, a.border, a.glow,
        onClick ? "cursor-pointer hover:scale-[1.02] hover:shadow-lg" : "cursor-default"
      )}
    >
      <div className="flex items-center justify-between mb-3">
        <div className={cn("w-10 h-10 rounded-xl flex items-center justify-center", `${a.bg}`)}>
          <Icon className={cn("w-5 h-5", a.text)} />
        </div>
        {onClick && <ArrowRight className="w-3.5 h-3.5 text-zinc-700 group-hover:text-zinc-400 transition-colors" />}
      </div>
      <p className="text-3xl font-black text-white tracking-tight">{value ?? 0}</p>
      <div className="flex items-center gap-2 mt-1">
        <p className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{label}</p>
        {trend && (
          <span className={cn("text-[9px] font-bold px-1.5 py-0.5 rounded-full", a.bg, a.text)}>{trend}</span>
        )}
      </div>
      {subtitle && <p className="text-[10px] text-zinc-600 mt-1">{subtitle}</p>}
    </motion.button>
  );
}

/* ────────────────────────────────────────────
 * SectionHeader — Consistent section labels
 * ──────────────────────────────────────────── */
interface SectionHeaderProps {
  icon: LucideIcon;
  iconColor?: string;
  title: string;
  action?: { label: string; onClick: () => void };
}

export function SectionHeader({ icon: Icon, iconColor = 'text-zinc-400', title, action }: SectionHeaderProps) {
  return (
    <div className="flex items-center justify-between mb-4">
      <div className="flex items-center gap-2">
        <Icon className={cn("w-4 h-4", iconColor)} />
        <h3 className="text-[11px] font-black text-zinc-400 uppercase tracking-[0.15em]">{title}</h3>
      </div>
      {action && (
        <button onClick={action.onClick} className="text-[10px] text-yellow-500 font-bold uppercase tracking-widest hover:text-yellow-400 transition-colors flex items-center gap-1">
          {action.label} <ArrowRight className="w-3 h-3" />
        </button>
      )}
    </div>
  );
}

/* ────────────────────────────────────────────
 * AlertBanner — Attention item row
 * ──────────────────────────────────────────── */
interface AlertBannerProps {
  icon: LucideIcon;
  text: string;
  accentColor: string;
  onClick?: () => void;
  delay?: number;
}

export function AlertBanner({ icon: Icon, text, accentColor, onClick, delay = 0 }: AlertBannerProps) {
  const a = ACCENT_MAP[accentColor] || ACCENT_MAP.amber;
  const Wrapper = onClick ? 'button' : 'div';

  return (
    <motion.div
      initial={{ opacity: 0, x: -8 }}
      animate={{ opacity: 1, x: 0 }}
      transition={{ delay, duration: 0.3 }}
    >
      <Wrapper
        onClick={onClick}
        className={cn(
          "w-full flex items-center justify-between px-4 py-3 rounded-xl border transition-all",
          a.bg, a.border,
          onClick && "hover:brightness-110 cursor-pointer"
        )}
      >
        <span className={cn("text-sm font-bold flex items-center gap-2", a.text)}>
          <Icon className="w-4 h-4" />
          {text}
        </span>
        {onClick && <ArrowRight className={cn("w-4 h-4", a.text)} />}
      </Wrapper>
    </motion.div>
  );
}

/* ────────────────────────────────────────────
 * ActivityFeed — Recent activity list
 * ──────────────────────────────────────────── */
interface ActivityItem {
  name: string;
  detail: string;
  badge?: string;
  badgeColor?: string;
  timestamp: string;
}

interface ActivityFeedProps {
  items: ActivityItem[];
  maxItems?: number;
  emptyText?: string;
}

export function ActivityFeed({ items, maxItems = 6, emptyText = 'No recent activity' }: ActivityFeedProps) {
  if (items.length === 0) {
    return <p className="text-zinc-600 text-xs text-center py-8">{emptyText}</p>;
  }

  return (
    <div className="space-y-0.5">
      {items.slice(0, maxItems).map((item, i) => (
        <div key={i} className="flex items-center justify-between py-2.5 px-2 rounded-lg hover:bg-zinc-800/30 transition-colors">
          <div className="flex items-center gap-3 min-w-0">
            <div className="w-8 h-8 rounded-full bg-zinc-800/80 flex items-center justify-center shrink-0 text-[10px] font-black text-zinc-500 border border-zinc-700/50">
              {(item.name || '?')[0].toUpperCase()}
            </div>
            <div className="min-w-0">
              <p className="text-xs text-white font-bold truncate">{item.name}</p>
              <p className="text-[10px] text-zinc-600 truncate">{item.detail}</p>
            </div>
          </div>
          <div className="flex items-center gap-2 shrink-0 ml-2">
            {item.badge && (
              <span className={cn("px-1.5 py-0.5 rounded text-[8px] font-black uppercase", item.badgeColor || 'bg-zinc-700 text-zinc-400')}>
                {item.badge}
              </span>
            )}
            <span className="text-[9px] text-zinc-700 whitespace-nowrap">{item.timestamp}</span>
          </div>
        </div>
      ))}
    </div>
  );
}

/* ────────────────────────────────────────────
 * ProgressBar — Horizontal bar
 * ──────────────────────────────────────────── */
interface ProgressBarProps {
  label: string;
  value: number;       // 0-100
  accentColor?: string;
  detail?: string;
}

export function ProgressBar({ label, value, accentColor = 'green', detail }: ProgressBarProps) {
  const clampedValue = Math.max(0, Math.min(100, value));
  const a = ACCENT_MAP[accentColor] || ACCENT_MAP.green;

  return (
    <div className="space-y-1.5">
      <div className="flex items-center justify-between">
        <span className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{label}</span>
        <span className={cn("text-xs font-black", a.text)}>{clampedValue}%</span>
      </div>
      <div className="h-2 bg-zinc-800 rounded-full overflow-hidden">
        <motion.div
          initial={{ width: 0 }}
          animate={{ width: `${clampedValue}%` }}
          transition={{ duration: 0.8, ease: [0.25, 0.46, 0.45, 0.94] }}
          className={cn("h-full rounded-full", clampedValue >= 80 ? 'bg-green-500' : clampedValue >= 50 ? 'bg-yellow-500' : 'bg-amber-500')}
        />
      </div>
      {detail && <p className="text-[9px] text-zinc-600">{detail}</p>}
    </div>
  );
}

/* ────────────────────────────────────────────
 * EmptyState — Placeholder
 * ──────────────────────────────────────────── */
interface EmptyStateProps {
  icon: LucideIcon;
  message: string;
  title?: string;
  description?: string;
  action?: { label: string; onClick: () => void };
}

export function EmptyState({ icon: Icon, message, title, description, action }: EmptyStateProps) {
  return (
    <div className="flex flex-col items-center justify-center py-10 text-center space-y-3">
      <div className="w-14 h-14 rounded-2xl bg-zinc-800/50 border border-zinc-700/50 flex items-center justify-center">
        <Icon className="w-7 h-7 text-zinc-600" />
      </div>
      {title && <h4 className="text-sm font-bold text-white">{title}</h4>}
      <p className="text-sm text-zinc-500 max-w-xs">{description || message}</p>
      {action && (
        <button onClick={action.onClick} className="text-xs font-bold text-yellow-500 uppercase tracking-widest hover:text-yellow-400 transition-colors flex items-center gap-1">
          {action.label} <ArrowRight className="w-3 h-3" />
        </button>
      )}
    </div>
  );
}

/* ────────────────────────────────────────────
 * QuickActionGrid — Action button row
 * ──────────────────────────────────────────── */
interface QuickAction {
  label: string;
  icon: LucideIcon;
  iconColor?: string;
  onClick: () => void;
}

interface QuickActionGridProps {
  actions: QuickAction[];
}

export function QuickActionGrid({ actions }: QuickActionGridProps) {
  return (
    <div className="flex flex-wrap gap-2">
      {actions.map(action => (
        <button
          key={action.label}
          onClick={action.onClick}
          className="flex items-center gap-2 px-4 py-2.5 bg-zinc-800/50 border border-zinc-700/50 rounded-xl text-xs font-bold text-zinc-300 hover:border-zinc-600 hover:text-white transition-all group"
        >
          <action.icon className={cn("w-3.5 h-3.5", action.iconColor || 'text-zinc-400')} />
          {action.label}
          <ArrowRight className="w-3 h-3 text-zinc-700 group-hover:text-zinc-400 transition-colors" />
        </button>
      ))}
    </div>
  );
}

/* ────────────────────────────────────────────
 * DashboardPanel — Card wrapper
 * ──────────────────────────────────────────── */
interface DashboardPanelProps {
  children: React.ReactNode;
  className?: string;
  delay?: number;
}

export function DashboardPanel({ children, className, delay = 0 }: DashboardPanelProps) {
  return (
    <motion.div
      initial={{ opacity: 0, y: 10 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ delay, duration: 0.35, ease: [0.25, 0.46, 0.45, 0.94] }}
      className={cn("bg-zinc-900/50 border border-zinc-800/50 rounded-2xl p-5", className)}
    >
      {children}
    </motion.div>
  );
}

/* ────────────────────────────────────────────
 * ChecklistItem — Task checklist row
 * ──────────────────────────────────────────── */
interface ChecklistItemProps {
  label: string;
  done: boolean;
  detail?: string;
  onClick?: () => void;
}

export function ChecklistItem({ label, done, detail, onClick }: ChecklistItemProps) {
  return (
    <button
      onClick={onClick}
      className={cn(
        "w-full flex items-center gap-3 px-4 py-3 rounded-xl border transition-all text-left",
        done
          ? "border-green-500/20 bg-green-500/5"
          : "border-zinc-800 bg-zinc-800/30 hover:border-zinc-700"
      )}
    >
      <div className={cn(
        "w-5 h-5 rounded-lg border-2 flex items-center justify-center shrink-0 transition-colors",
        done ? "border-green-500 bg-green-500/20" : "border-zinc-600"
      )}>
        {done && <span className="text-green-400 text-[10px] font-black">✓</span>}
      </div>
      <div className="min-w-0 flex-1">
        <p className={cn("text-xs font-bold", done ? "text-green-400" : "text-white")}>{label}</p>
        {detail && <p className="text-[10px] text-zinc-600 mt-0.5">{detail}</p>}
      </div>
      {!done && onClick && <ArrowRight className="w-3 h-3 text-zinc-600 shrink-0" />}
    </button>
  );
}
