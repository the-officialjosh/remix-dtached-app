import { useState } from 'react';
import { Sun, Moon, Globe, X } from 'lucide-react';
import { motion, AnimatePresence } from 'motion/react';
import { useLanguage } from '../../lib/LanguageContext';
import { useTheme } from '../../lib/ThemeContext';
import { cn } from '../../lib/utils';

interface PreferencesModalProps {
  open: boolean;
  onClose: () => void;
}

export default function PreferencesModal({ open, onClose }: PreferencesModalProps) {
  const { language, setLanguage } = useLanguage();
  const { isDark, toggleTheme } = useTheme();

  const handleContinue = () => {
    localStorage.setItem('dtached-preferences-set', 'true');
    onClose();
  };

  return (
    <AnimatePresence>
      {open && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          className="fixed inset-0 z-[100] flex items-center justify-center p-4 bg-black/70 backdrop-blur-sm"
          onClick={handleContinue}
        >
          <motion.div
            initial={{ opacity: 0, scale: 0.9, y: 20 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            exit={{ opacity: 0, scale: 0.9, y: 20 }}
            transition={{ type: 'spring', damping: 25 }}
            className="bg-zinc-900 border border-zinc-800 rounded-2xl p-8 max-w-sm w-full shadow-2xl"
            onClick={(e) => e.stopPropagation()}
          >
            {/* Header */}
            <div className="text-center mb-8">
              <img src="/logo.png" alt="Dtached" className="w-32 mx-auto mb-4" />
              <h2 className="text-white text-lg font-bold">Welcome to Dtached</h2>
              <p className="text-zinc-500 text-sm mt-1">Set your preferences</p>
            </div>

            {/* Language Selection */}
            <div className="mb-6">
              <label className="text-[10px] font-black text-zinc-500 uppercase tracking-widest mb-3 flex items-center gap-2">
                <Globe className="w-3.5 h-3.5" /> Language
              </label>
              <div className="flex gap-2 mt-2">
                <button
                  onClick={() => setLanguage('fr')}
                  className={cn(
                    "flex-1 py-3 rounded-xl text-sm font-bold transition-all border",
                    language === 'fr'
                      ? "bg-yellow-500 text-black border-yellow-500"
                      : "bg-zinc-800 text-zinc-400 border-zinc-700 hover:border-zinc-600"
                  )}
                >
                  🇫🇷 Français
                </button>
                <button
                  onClick={() => setLanguage('en')}
                  className={cn(
                    "flex-1 py-3 rounded-xl text-sm font-bold transition-all border",
                    language === 'en'
                      ? "bg-yellow-500 text-black border-yellow-500"
                      : "bg-zinc-800 text-zinc-400 border-zinc-700 hover:border-zinc-600"
                  )}
                >
                  🇬🇧 English
                </button>
              </div>
            </div>

            {/* Theme Selection */}
            <div className="mb-8">
              <label className="text-[10px] font-black text-zinc-500 uppercase tracking-widest mb-3 flex items-center gap-2">
                {isDark ? <Moon className="w-3.5 h-3.5" /> : <Sun className="w-3.5 h-3.5" />} Theme
              </label>
              <div className="flex gap-2 mt-2">
                <button
                  onClick={() => { if (!isDark) toggleTheme(); }}
                  className={cn(
                    "flex-1 py-3 rounded-xl text-sm font-bold transition-all border",
                    isDark
                      ? "bg-yellow-500 text-black border-yellow-500"
                      : "bg-zinc-800 text-zinc-400 border-zinc-700 hover:border-zinc-600"
                  )}
                >
                  🌙 Dark
                </button>
                <button
                  onClick={() => { if (isDark) toggleTheme(); }}
                  className={cn(
                    "flex-1 py-3 rounded-xl text-sm font-bold transition-all border",
                    !isDark
                      ? "bg-yellow-500 text-black border-yellow-500"
                      : "bg-zinc-800 text-zinc-400 border-zinc-700 hover:border-zinc-600"
                  )}
                >
                  ☀️ Light
                </button>
              </div>
            </div>

            {/* Continue button */}
            <button
              onClick={handleContinue}
              className="w-full py-4 bg-yellow-500 text-black font-black uppercase tracking-widest rounded-xl hover:bg-yellow-400 transition-all text-sm"
            >
              Continue
            </button>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  );
}
