import { useLanguage } from '../../../lib/LanguageContext';

const LABEL_KEY: Record<string, string> = {
  UNPROCESSED_EVENT: 'admin.reconciliation.discrepancy.unprocessed_event',
  ORPHANED_CHARGE: 'admin.reconciliation.discrepancy.orphaned_charge',
};

const PALETTE: Record<string, string> = {
  UNPROCESSED_EVENT: 'text-orange-300 bg-orange-500/10 border border-orange-500/20',
  ORPHANED_CHARGE: 'text-red-300 bg-red-500/10 border border-red-500/20',
};

export default function DiscrepancyBadge({ type }: { type: string | null | undefined }) {
  const { t } = useLanguage();
  if (!type) return null;
  const palette = PALETTE[type] ?? 'text-zinc-300 bg-zinc-500/10';
  const label = LABEL_KEY[type] ? t(LABEL_KEY[type]) : type;

  return (
    <span
      aria-label={`discrepancy-${type.toLowerCase()}`}
      className={`inline-flex items-center text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded ${palette}`}
    >
      {label}
    </span>
  );
}
