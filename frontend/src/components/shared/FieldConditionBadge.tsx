import { useLanguage } from '../../lib/LanguageContext';
import type { ScheduleFieldCondition } from '../../lib/api/schedule';

/**
 * A.8 follow-up (#918) — small color-coded badge surfacing a field's
 * playability rating on schedule cards and the game-detail page.
 *
 * Color contract (matches the issue spec):
 *   EXCELLENT → green-400
 *   GOOD      → blue-400
 *   FAIR      → yellow-400
 *   POOR      → red-400
 *
 * Renders nothing when {@code condition} is null/undefined so callers can
 * safely splat it onto cards without conditional wrappers.
 *
 * Accessibility: the visible label is the translated condition name and
 * the {@code aria-label} restates {@code "Field condition: <name>"} so
 * screen readers don't have to infer context from a single word.
 */
export interface FieldConditionBadgeProps {
  condition: ScheduleFieldCondition | null | undefined;
  className?: string;
}

const PALETTE: Record<ScheduleFieldCondition, string> = {
  EXCELLENT: 'text-green-400 bg-green-500/10 border-green-500/30',
  GOOD: 'text-blue-400 bg-blue-500/10 border-blue-500/30',
  FAIR: 'text-yellow-400 bg-yellow-500/10 border-yellow-500/30',
  POOR: 'text-red-400 bg-red-500/10 border-red-500/30',
};

const LABEL_KEY: Record<ScheduleFieldCondition, string> = {
  EXCELLENT: 'events.field.condition.excellent',
  GOOD: 'events.field.condition.good',
  FAIR: 'events.field.condition.fair',
  POOR: 'events.field.condition.poor',
};

export default function FieldConditionBadge({
  condition,
  className = '',
}: FieldConditionBadgeProps) {
  const { t } = useLanguage();
  if (!condition) return null;
  const accent = PALETTE[condition];
  const label = t(LABEL_KEY[condition]);
  const ariaLabel = `${t('events.field.condition.label')}: ${label}`;

  return (
    <span
      role="status"
      aria-label={ariaLabel}
      className={`text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded-full border ${accent} ${className}`}
    >
      {label}
    </span>
  );
}
