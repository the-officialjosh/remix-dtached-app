import React from 'react';
import { Shield, Camera, Image as ImageIcon } from 'lucide-react';
import { motion } from 'motion/react';
import PremiumPaywall from '../team/PremiumPaywall';
import { useLanguage } from '../../lib/LanguageContext';
import { useFeatureFlags } from '../../lib/useFeatureFlags';

interface MediaPageProps {
  isPremium: boolean;
  onUnlock: () => void;
}

export default function MediaPage({ isPremium, onUnlock }: MediaPageProps) {
  const { t } = useLanguage();
  const flags = useFeatureFlags();

  return (
    <div className="space-y-12">
      <div className="flex items-end justify-between">
        <div>
          <h2 className="text-5xl font-black text-white tracking-tighter italic uppercase mb-2">{t('media.title')}</h2>
          <p className="text-zinc-500 font-medium">{t('media.subtitle')}</p>
        </div>
      </div>

      {!flags.mediaGallery ? (
        <motion.div
          initial={{ opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          className="relative bg-zinc-900/50 border border-zinc-800 rounded-3xl p-12 md:p-20 text-center overflow-hidden"
        >
          <div className="absolute inset-0 bg-gradient-to-br from-purple-500/5 via-transparent to-pink-500/5" />
          <div className="absolute top-0 left-0 right-0 h-px bg-gradient-to-r from-transparent via-purple-500/30 to-transparent" />
          <div className="relative space-y-6">
            <div className="w-20 h-20 mx-auto bg-zinc-800/80 rounded-3xl flex items-center justify-center border border-zinc-700/50">
              <ImageIcon className="w-10 h-10 text-purple-400/60" />
            </div>
            <h3 className="text-3xl md:text-4xl font-black text-white uppercase tracking-tighter italic">
              {t('media.coming_soon')}
            </h3>
            <p className="text-sm md:text-base text-zinc-500 max-w-lg mx-auto leading-relaxed">
              {t('media.coming_soon_desc')}
            </p>

            {/* Skeleton gallery preview */}
            <div className="max-w-lg mx-auto mt-8 grid grid-cols-3 gap-3">
              {[...Array(6)].map((_, i) => (
                <motion.div
                  key={i}
                  initial={{ opacity: 0 }}
                  animate={{ opacity: 1 }}
                  transition={{ delay: 0.4 + i * 0.08 }}
                  className="aspect-square rounded-xl bg-zinc-800/30 border border-zinc-800/50 flex items-center justify-center"
                >
                  <Camera className="w-5 h-5 text-zinc-800" />
                </motion.div>
              ))}
            </div>
          </div>
        </motion.div>
      ) : !isPremium ? (
        <PremiumPaywall onUnlock={onUnlock} />
      ) : (
        <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-4 gap-4">
          {[...Array(12)].map((_, i) => (
            <motion.div 
              key={i}
              initial={{ opacity: 0, scale: 0.9 }}
              animate={{ opacity: 1, scale: 1 }}
              transition={{ delay: i * 0.05 }}
              className="aspect-square rounded-2xl overflow-hidden bg-zinc-900 border border-zinc-800 group relative cursor-pointer"
            >
              <img 
                src={`https://picsum.photos/seed/sports-${i}/800/800`} 
                alt="Tournament"
                className="w-full h-full object-cover transition-transform duration-500 group-hover:scale-110"
                referrerPolicy="no-referrer"
              />
              <div className="absolute inset-0 bg-black/40 opacity-0 group-hover:opacity-100 transition-opacity flex items-center justify-center">
                <Camera className="text-white w-8 h-8" />
              </div>
            </motion.div>
          ))}
        </div>
      )}
    </div>
  );
}
