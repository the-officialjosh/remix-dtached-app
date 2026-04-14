import React, { createContext, useContext, useState } from 'react';
import { translations } from './translations';

type Language = 'fr' | 'en';

interface LanguageContextType {
  language: Language;
  setLanguage: (lang: Language) => void;
  hasChosen: boolean;
  setHasChosen: (chosen: boolean) => void;
  t: (key: string) => string;
}

const LanguageContext = createContext<LanguageContextType>({
  language: 'fr',
  setLanguage: () => {},
  hasChosen: false,
  setHasChosen: () => {},
  t: (key: string) => key,
});

/**
 * Derive a human-readable English fallback from a translation key.
 * Used when a key is missing from translations (dev warns, prod shows this silently).
 * Example: 'admin.operation' -> 'Operation', 'common.retry_now' -> 'Retry Now'
 */
function deriveFallback(key: string): string {
  const last = key.split('.').pop() ?? key;
  return last
    .replace(/_/g, ' ')
    .replace(/\b\w/g, (c) => c.toUpperCase());
}

export function LanguageProvider({ children }: { children: React.ReactNode }) {
  const [language, setLanguageState] = useState<Language>(() => {
    const saved = localStorage.getItem('dtached-lang');
    return (saved as Language) || 'fr';
  });
  const [hasChosen, setHasChosenState] = useState(() => {
    return localStorage.getItem('dtached-lang-chosen') === 'true';
  });

  const setLanguage = (lang: Language) => {
    setLanguageState(lang);
    localStorage.setItem('dtached-lang', lang);
  };

  const setHasChosen = (chosen: boolean) => {
    setHasChosenState(chosen);
    localStorage.setItem('dtached-lang-chosen', String(chosen));
  };

  const t = (key: string): string => {
    const entry = translations[key];
    if (entry) {
      return entry[language] || entry.en || deriveFallback(key);
    }
    if (import.meta.env.DEV) {
      // eslint-disable-next-line no-console
      console.warn(`[i18n] Missing key: ${key}`);
    }
    return deriveFallback(key);
  };

  return (
    <LanguageContext.Provider value={{ language, setLanguage, hasChosen, setHasChosen, t }}>
      {children}
    </LanguageContext.Provider>
  );
}

export const useLanguage = () => useContext(LanguageContext);
