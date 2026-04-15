import type { LucideIcon } from 'lucide-react';
import { cn } from '../../lib/utils';

export type FeatureAccent =
  | 'cyan'
  | 'green'
  | 'purple'
  | 'pink'
  | 'red'
  | 'orange'
  | 'amber'
  | 'blue'
  | 'yellow';

interface FeatureCardProps {
  /** Lucide icon rendered in the card's icon slot. */
  icon: LucideIcon;
  /** Card title (kept short — uppercase for athletic styling). */
  title: string;
  /** Supporting body copy describing the feature. */
  description: string;
  /** Accent colour applied to the icon, border, and tinted background. */
  accent?: FeatureAccent;
  /** Optional class names appended to the outer wrapper. */
  className?: string;
}

/**
 * Static class lookup for each accent. Tailwind's JIT must see complete
 * class names at build time, so we cannot template the colour into a
 * dynamic string like `bg-${accent}-500/10`.
 */
const ACCENT_CLASSES: Record<
  FeatureAccent,
  { bg: string; border: string; icon: string }
> = {
  cyan: {
    bg: 'bg-cyan-500/10',
    border: 'border-cyan-500/20',
    icon: 'text-cyan-400',
  },
  green: {
    bg: 'bg-green-500/10',
    border: 'border-green-500/20',
    icon: 'text-green-400',
  },
  purple: {
    bg: 'bg-purple-500/10',
    border: 'border-purple-500/20',
    icon: 'text-purple-400',
  },
  pink: {
    bg: 'bg-pink-500/10',
    border: 'border-pink-500/20',
    icon: 'text-pink-400',
  },
  red: {
    bg: 'bg-red-500/10',
    border: 'border-red-500/20',
    icon: 'text-red-400',
  },
  orange: {
    bg: 'bg-orange-500/10',
    border: 'border-orange-500/20',
    icon: 'text-orange-400',
  },
  amber: {
    bg: 'bg-amber-500/10',
    border: 'border-amber-500/20',
    icon: 'text-amber-400',
  },
  blue: {
    bg: 'bg-blue-500/10',
    border: 'border-blue-500/20',
    icon: 'text-blue-400',
  },
  yellow: {
    bg: 'bg-yellow-500/10',
    border: 'border-yellow-500/20',
    icon: 'text-yellow-500',
  },
};

/**
 * Landing-page feature card — icon + title + description with an accent
 * tint. Used in repeating grids on the marketing surface (e.g.
 * "What to Expect", "Platform Highlights").
 */
export default function FeatureCard({
  icon: Icon,
  title,
  description,
  accent = 'yellow',
  className,
}: FeatureCardProps) {
  const tone = ACCENT_CLASSES[accent];
  return (
    <div
      className={cn(
        'relative rounded-2xl border p-6 space-y-4 transition-all duration-300',
        tone.bg,
        tone.border,
        className,
      )}
    >
      <div className="flex items-center gap-3">
        <div className="fc-icon-slot w-10 h-10 rounded-xl flex items-center justify-center bg-surface-card border border-edge">
          <Icon className={cn('w-5 h-5', tone.icon)} />
        </div>
        <h3 className="font-heading text-sm font-bold text-content-heading uppercase tracking-wider">
          {title}
        </h3>
      </div>
      <p className="font-body text-xs text-content-muted leading-relaxed">{description}</p>
    </div>
  );
}
