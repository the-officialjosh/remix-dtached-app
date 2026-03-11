import React from 'react';
import { Image as ImageIcon, Camera, Video, Film } from 'lucide-react';
import { motion } from 'motion/react';
import { useLanguage } from '../../lib/LanguageContext';
import { useFeatureFlags } from '../../lib/useFeatureFlags';

export default function MediaPage() {
  const { t } = useLanguage();
  const flags = useFeatureFlags();

  // Coming-soon state when flag is off
  if (!flags.mediaGallery) {
    return (
      <div className="space-y-12">
        <div>
          <h2 className="text-5xl font-black text-white tracking-tighter italic uppercase mb-2">{t('media.title')}</h2>
          <p className="text-zinc-500 font-medium">{t('media.subtitle')}</p>
        </div>

        <div className="space-y-8">
          {/* Hero */}
          <motion.div
            initial={{ opacity: 0, y: 30 }}
            animate={{ opacity: 1, y: 0 }}
            className="relative overflow-hidden rounded-[2rem] border border-zinc-800"
          >
            <div className="absolute inset-0 bg-gradient-to-br from-zinc-900 via-zinc-950 to-black" />
            <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top_right,_rgba(168,85,247,0.08),_transparent_55%)]" />
            <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_bottom_left,_rgba(236,72,153,0.05),_transparent_50%)]" />
            <div className="absolute top-0 left-0 right-0 h-px bg-gradient-to-r from-transparent via-purple-500/40 to-transparent" />

            <div className="absolute top-10 right-10 w-52 h-52 bg-purple-500/6 rounded-full blur-[90px] animate-pulse" />
            <div className="absolute bottom-10 left-20 w-40 h-40 bg-pink-500/5 rounded-full blur-[70px] animate-pulse" style={{ animationDelay: '1.5s' }} />

            <div className="relative px-8 py-16 md:px-16 md:py-24">
              <div className="max-w-3xl mx-auto text-center space-y-8">
                <motion.div
                  initial={{ scale: 0.8, opacity: 0 }}
                  animate={{ scale: 1, opacity: 1 }}
                  transition={{ delay: 0.2, type: 'spring', stiffness: 200 }}
                  className="relative w-24 h-24 mx-auto"
                >
                  <div className="absolute inset-0 bg-purple-500/20 rounded-3xl blur-xl animate-pulse" />
                  <div className="relative w-full h-full bg-gradient-to-br from-purple-500/20 to-pink-500/10 rounded-3xl border border-purple-500/20 flex items-center justify-center backdrop-blur-sm">
                    <Camera className="w-12 h-12 text-purple-400" />
                  </div>
                </motion.div>

                <div className="space-y-4">
                  <motion.h3
                    initial={{ opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    transition={{ delay: 0.3 }}
                    className="text-4xl md:text-6xl font-black text-white uppercase tracking-tighter italic"
                  >
                    {t('media.coming_soon')}
                  </motion.h3>
                  <motion.p
                    initial={{ opacity: 0 }}
                    animate={{ opacity: 1 }}
                    transition={{ delay: 0.4 }}
                    className="text-base md:text-lg text-zinc-400 max-w-xl mx-auto leading-relaxed"
                  >
                    {t('media.coming_soon_desc')}
                  </motion.p>
                </div>
              </div>
            </div>
          </motion.div>

          {/* Media Type Cards */}
          <motion.div
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.4 }}
            className="grid grid-cols-1 md:grid-cols-3 gap-4"
          >
            {[
              { icon: Camera, label: t('media.photos_label'), desc: t('media.photos_desc'), color: 'text-purple-400', bg: 'bg-purple-500/10', border: 'border-purple-500/20' },
              { icon: Video, label: t('media.videos_label'), desc: t('media.videos_desc'), color: 'text-pink-400', bg: 'bg-pink-500/10', border: 'border-pink-500/20' },
              { icon: Film, label: t('media.highlights_label'), desc: t('media.highlights_desc'), color: 'text-amber-400', bg: 'bg-amber-500/10', border: 'border-amber-500/20' },
            ].map((item, i) => (
              <motion.div
                key={i}
                initial={{ opacity: 0, y: 10 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ delay: 0.5 + i * 0.1 }}
                className={`bg-zinc-900/40 border border-zinc-800 rounded-2xl p-6 text-center space-y-3 hover:${item.border} transition-colors`}
              >
                <div className={`w-14 h-14 ${item.bg} rounded-2xl flex items-center justify-center mx-auto`}>
                  <item.icon className={`w-7 h-7 ${item.color}`} />
                </div>
                <h4 className="text-sm font-black text-white uppercase tracking-wider">{item.label}</h4>
                <p className="text-xs text-zinc-500 leading-relaxed">{item.desc}</p>
              </motion.div>
            ))}
          </motion.div>

          {/* Skeleton Gallery Grid */}
          <motion.div
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.7 }}
          >
            <div className="flex items-center justify-between mb-4">
              <h3 className="text-sm font-bold text-zinc-500 uppercase tracking-widest">{t('schedule.preview')}</h3>
              <span className="text-[9px] font-bold text-zinc-600 uppercase tracking-widest bg-zinc-800/50 px-3 py-1 rounded-full">{t('schedule.sample')}</span>
            </div>
            <div className="grid grid-cols-3 md:grid-cols-4 lg:grid-cols-6 gap-3">
              {[...Array(12)].map((_, i) => (
                <motion.div
                  key={i}
                  initial={{ opacity: 0, scale: 0.95 }}
                  animate={{ opacity: 1, scale: 1 }}
                  transition={{ delay: 0.8 + i * 0.04 }}
                  className="aspect-square rounded-xl bg-zinc-800/20 border border-zinc-800/50 flex items-center justify-center group hover:border-zinc-700/50 transition-colors"
                >
                  {i % 4 === 3 ? (
                    <Video className="w-5 h-5 text-zinc-800 group-hover:text-zinc-700 transition-colors" />
                  ) : (
                    <ImageIcon className="w-5 h-5 text-zinc-800 group-hover:text-zinc-700 transition-colors" />
                  )}
                </motion.div>
              ))}
            </div>
          </motion.div>
        </div>
      </div>
    );
  }

  // Live media gallery (when flag is ON)
  return (
    <div className="space-y-12">
      <div>
        <h2 className="text-5xl font-black text-white tracking-tighter italic uppercase mb-2">{t('media.title')}</h2>
        <p className="text-zinc-500 font-medium">{t('media.subtitle')}</p>
      </div>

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
    </div>
  );
}
