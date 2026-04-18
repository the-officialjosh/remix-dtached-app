import { Lock } from 'lucide-react';
import type { Player } from '../../../types';
import { useLanguage } from '../../../lib/LanguageContext';
import { useAuth } from '../../../lib/AuthContext';
import { PlayerCard3D } from './PlayerCard3D';
import { TIERS, type CardTier } from './tierConfig';

interface TierPreviewSectionProps {
  player: Player;
}

const PREVIEW_TIERS: CardTier[] = [2, 3, 4];

export default function TierPreviewSection({ player }: TierPreviewSectionProps) {
  const { t } = useLanguage();
  const { user } = useAuth();

  const isUnlocked = (tier: CardTier): boolean => {
    if (tier === 2) return !!user?.emailConfirmed;
    if (tier === 3) return !!player.teamName;
    // Tier 4 unlock arrives in PR2 via player.maxUnlockedCardTier; until then, locked.
    return false;
  };

  const lockCopy = (tier: CardTier): string => {
    if (tier === 2) return t('player.card.unlock_tier2');
    if (tier === 3) return t('player.card.unlock_tier3');
    return t('player.card.unlock_tier4');
  };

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
          {PREVIEW_TIERS.map((tier) => {
            const t_ = TIERS[tier];
            const unlocked = isUnlocked(tier);
            return (
              <div
                key={tier}
                className="relative w-[220px] shrink-0 snap-start lg:w-auto"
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
                </div>
                <div className="mt-3 space-y-0.5 text-center">
                  <p className="text-[10px] font-black uppercase tracking-widest text-yellow-500">
                    {t(`player.card.tier_labels.${t_.label.toLowerCase()}`)}
                  </p>
                  <p className="text-[10px] font-bold uppercase tracking-widest text-zinc-500">
                    {t_.sublabel}
                  </p>
                </div>
              </div>
            );
          })}
        </div>
      </div>
    </section>
  );
}
