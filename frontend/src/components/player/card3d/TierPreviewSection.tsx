import { isPresent } from '../../../lib/utils';
import { useState } from 'react';
import { Lock } from 'lucide-react';
import type { Player } from '../../../types';
import { useLanguage } from '../../../lib/LanguageContext';
import { isProfileComplete } from '../../../lib/profileCompleteness';
import { Modal } from '../../shared/Modal';
import { PlayerCard3D } from './PlayerCard3D';
import { TIERS, type CardTier } from './tierConfig';

interface TierPreviewSectionProps {
  player: Player;
  activeTier?: CardTier;
  onSelectTier?: (tier: CardTier) => Promise<void> | void;
  onAlreadyActive?: () => void;
}

const ALL_TIERS: CardTier[] = [1, 2, 3, 4];

export default function TierPreviewSection({
  player,
  activeTier = 1,
  onSelectTier,
  onAlreadyActive,
}: TierPreviewSectionProps) {
  const { t } = useLanguage();
  const [pending, setPending] = useState<CardTier | null>(null);
  const [busy, setBusy] = useState(false);

  const isUnlocked = (tier: CardTier): boolean => {
    if (tier === 1) return true;
    if (tier === 2) return isProfileComplete(player);
    if (tier === 3) return !!player.teamName;
    if (tier === 4) return (player.maxUnlockedCardTier ?? 1) >= 4;
    return false;
  };

  const orderedTiers: CardTier[] = [
    ...ALL_TIERS.filter(isUnlocked),
    ...ALL_TIERS.filter((tier) => !isUnlocked(tier)),
  ];

  const lockCopy = (tier: CardTier): string => {
    if (tier === 2) return t('player.card.unlock_tier2');
    if (tier === 3) return t('player.card.unlock_tier3');
    return t('player.card.unlock_tier4');
  };

  const handleTap = (tier: CardTier) => {
    if (!isUnlocked(tier)) return;
    if (tier === activeTier) {
      onAlreadyActive?.();
      return;
    }
    if (!onSelectTier) return;
    setPending(tier);
  };

  const handleConfirm = async () => {
    if (!isPresent(pending) || !onSelectTier) return;
    setBusy(true);
    try {
      await onSelectTier(pending);
      setPending(null);
    } finally {
      setBusy(false);
    }
  };

  const pendingLabel = isPresent(pending) ? TIERS[pending].label : '';

  return (
    <section className="space-y-4" data-testid="tier-preview-section">
      <div className="flex items-center justify-between">
        <h3 className="text-sm font-black uppercase italic tracking-tighter text-white">
          {t('player.card.preview_tiers_title')}
        </h3>
        <span className="text-[10px] font-bold uppercase tracking-widest text-zinc-500">
          {t('player.card.preview_subtitle')}
        </span>
      </div>

      <div className="-mx-4 overflow-x-auto px-4 pb-2 [scrollbar-width:none] [&::-webkit-scrollbar]:hidden">
        <div className="flex gap-4 snap-x snap-mandatory lg:grid lg:grid-cols-3 lg:gap-5">
          {orderedTiers.map((tier) => {
            const t_ = TIERS[tier];
            const unlocked = isUnlocked(tier);
            const isActive = tier === activeTier;
            return (
              <button
                type="button"
                key={tier}
                onClick={() => handleTap(tier)}
                disabled={!unlocked}
                className={`relative w-[220px] shrink-0 snap-start text-left lg:w-auto ${unlocked ? 'cursor-pointer' : 'cursor-default'}`}
                aria-label={`${t_.label}${unlocked ? '' : ' — ' + lockCopy(tier)}`}
              >
                <div className="relative overflow-hidden rounded-[20px]">
                  <PlayerCard3D
                    player={player}
                    tier={tier}
                    interactive={false}
                    controlsEnabled={false}
                    compact
                  />
                  {!unlocked && (
                    <div className="pointer-events-none absolute inset-0 flex flex-col items-center justify-center gap-2 bg-black/45 px-3 backdrop-blur-[2px]">
                      <Lock className="h-5 w-5 text-yellow-500" />
                      <span className="text-center text-[10px] font-black uppercase tracking-widest text-yellow-400">
                        {lockCopy(tier)}
                      </span>
                    </div>
                  )}
                  {unlocked && isActive && (
                    <div className="pointer-events-none absolute right-2 top-2 rounded-full bg-yellow-500/90 px-2 py-0.5 text-[9px] font-black uppercase tracking-widest text-on-accent">
                      Active
                    </div>
                  )}
                </div>
                <div className="mt-3 space-y-0.5 text-center">
                  <p className="text-[10px] font-black uppercase tracking-widest text-yellow-500">
                    {t(`player.card.tier_labels.${t_.label.toLowerCase()}`)}
                  </p>
                  <p className="text-[10px] font-bold uppercase tracking-widest text-zinc-500">
                    {t_.sublabel}
                  </p>
                </div>
              </button>
            );
          })}
        </div>
      </div>

      <Modal open={isPresent(pending)} onClose={() => !busy && setPending(null)} size="sm">
        <div className="p-6">
          <h4 className="text-lg font-black uppercase italic tracking-tighter text-white">
            {t('player.card.switch_title')}
          </h4>
          <p className="mt-3 text-sm text-zinc-400">
            {t('player.card.switch_body').replace('{{label}}', pendingLabel)}
          </p>
          <div className="mt-6 flex gap-3">
            <button
              type="button"
              onClick={() => setPending(null)}
              disabled={busy}
              className="flex-1 rounded-xl border border-zinc-700 bg-zinc-800/60 px-4 py-2.5 text-sm font-bold text-zinc-200 disabled:opacity-50"
            >
              {t('player.card.switch_cancel')}
            </button>
            <button
              type="button"
              onClick={handleConfirm}
              disabled={busy}
              className="flex-1 rounded-xl bg-yellow-500 px-4 py-2.5 text-sm font-black uppercase tracking-widest text-on-accent disabled:opacity-50"
            >
              {t('player.card.switch_confirm')}
            </button>
          </div>
        </div>
      </Modal>
    </section>
  );
}
