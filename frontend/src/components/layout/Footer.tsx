import { Trophy, Instagram, Mail, Calendar, MapPin, Globe, Heart, ExternalLink, Sun, Moon } from 'lucide-react';
import { useLanguage } from '../../lib/LanguageContext';
import { useTheme } from '../../lib/ThemeContext';
import { cn } from '../../lib/utils';
import { useFeatureFlags } from '../../lib/useFeatureFlags';
import type { TournamentEvent } from '../../types';

export default function Footer({ publishedEvents = [] }: { publishedEvents?: TournamentEvent[] }) {
  const { language, setLanguage, t } = useLanguage();
  const { isDark, toggleTheme } = useTheme();
  const flags = useFeatureFlags();

  // Derive event date from published events
  const FR_MONTHS = ['', 'Janvier', 'Février', 'Mars', 'Avril', 'Mai', 'Juin', 'Juillet', 'Août', 'Septembre', 'Octobre', 'Novembre', 'Décembre'];
  const EN_MONTHS = ['', 'January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'];

  const getFooterDate = () => {
    if (publishedEvents.length === 0) return t('footer.date');
    const sorted = [...publishedEvents].sort((a, b) => (a.startDate || '').localeCompare(b.startDate || ''));
    const first = sorted[0];
    const last = sorted[sorted.length - 1];
    const startDate = first?.startDate;
    const endDate = last?.endDate || last?.startDate;
    if (!startDate) return t('footer.date');
    const s = new Date(startDate + 'T00:00:00');
    const e = endDate ? new Date(endDate + 'T00:00:00') : s;
    const sDay = s.getDate();
    const eDay = e.getDate();
    const sMonth = s.getMonth() + 1;
    const sYear = s.getFullYear();
    const months = language === 'fr' ? FR_MONTHS : EN_MONTHS;
    const monthName = months[sMonth];
    if (sDay === eDay || startDate === endDate) {
      return language === 'fr' ? `${sDay} ${monthName}, ${sYear}` : `${monthName} ${sDay}, ${sYear}`;
    }
    return language === 'fr' ? `${sDay}–${eDay} ${monthName}, ${sYear}` : `${monthName} ${sDay}–${eDay}, ${sYear}`;
  };

  const footerDate = getFooterDate();

  const quickLinks = [
    { label: t('footer.home'), href: '/' },
    ...(flags.events ? [{ label: t('footer.events'), href: '/events' }] : []),
    { label: t('nav.leaderboard'), href: '/leaderboard' },
    ...(flags.standings ? [{ label: t('nav.standings'), href: '/standings' }] : []),
    ...(flags.schedule ? [{ label: t('nav.schedule'), href: '/schedule' }] : []),
    { label: t('nav.store'), href: 'https://dtachedsports.com', external: true },
  ];

  const supportLinks = [
    { label: t('footer.rules'), href: '/rules' },
    { label: t('footer.help'), href: '/help' },
    { label: t('footer.privacy'), href: '/privacy' },
    { label: t('footer.terms'), href: '/terms' },
  ];

  return (
    <footer className="bg-zinc-950 border-t border-edge mt-20">
      <div className="max-w-7xl mx-auto px-6 py-14">
        <div className="grid grid-cols-1 md:grid-cols-12 gap-10 md:gap-8">

          {/* ── Brand Column ── */}
          <div className="md:col-span-4 space-y-5">
            <img src="/logo.png" alt="Dtached" style={{ width: '140px', height: 'auto' }} />
            <p className="text-sm text-content-muted leading-relaxed max-w-xs">
              {t('footer.tagline')}
            </p>

            {/* Social Icons */}
            <div className="space-y-3">
              <p className="text-[10px] font-black text-content-muted uppercase tracking-[0.2em]">{t('footer.follow_us')}</p>
              <div className="flex gap-2">
                <a
                  href="https://www.instagram.com/dtachedsports/"
                  target="_blank"
                  rel="noopener noreferrer"
                  className="w-9 h-9 bg-surface-card border border-edge rounded-xl flex items-center justify-center hover:bg-yellow-500 hover:border-yellow-500 hover:text-zinc-950 text-content-muted transition-all duration-200"
                >
                  <Instagram className="w-4 h-4" />
                </a>
                <a
                  href="https://www.tiktok.com/@dtachedsports"
                  target="_blank"
                  rel="noopener noreferrer"
                  className="w-9 h-9 bg-surface-card border border-edge rounded-xl flex items-center justify-center hover:bg-yellow-500 hover:border-yellow-500 hover:text-zinc-950 text-content-muted transition-all duration-200"
                >
                  <svg className="w-4 h-4" viewBox="0 0 24 24" fill="currentColor"><path d="M19.59 6.69a4.83 4.83 0 01-3.77-4.25V2h-3.45v13.67a2.89 2.89 0 01-2.88 2.5 2.89 2.89 0 01-2.89-2.89 2.89 2.89 0 012.89-2.89c.28 0 .54.04.79.1v-3.5a6.37 6.37 0 00-.79-.05A6.34 6.34 0 003.15 15.2a6.34 6.34 0 006.34 6.34 6.34 6.34 0 006.34-6.34V8.73a8.19 8.19 0 004.76 1.52v-3.4a4.85 4.85 0 01-1-.16z"/></svg>
                </a>
                <a
                  href="mailto:info@dtachedsports.com"
                  className="w-9 h-9 bg-surface-card border border-edge rounded-xl flex items-center justify-center hover:bg-yellow-500 hover:border-yellow-500 hover:text-zinc-950 text-content-muted transition-all duration-200"
                >
                  <Mail className="w-4 h-4" />
                </a>
              </div>
            </div>
          </div>

          {/* ── Quick Links ── */}
          <div className="md:col-span-2 space-y-4">
            <h4 className="text-[10px] font-black text-content-heading uppercase tracking-[0.2em]">{t('footer.quick_links')}</h4>
            <ul className="space-y-2.5">
              {quickLinks.map(link => (
                <li key={link.label}>
                  <a
                    href={link.href}
                    {...(link.external ? { target: '_blank', rel: 'noopener noreferrer' } : {})}
                    className="text-sm text-content-muted hover:text-yellow-500 transition-colors flex items-center gap-1 group"
                  >
                    {link.label}
                    {link.external && <ExternalLink className="w-3 h-3 opacity-50" />}
                  </a>
                </li>
              ))}
            </ul>
          </div>

          {/* ── Event Info ── */}
          <div className="md:col-span-3 space-y-4">
            <h4 className="text-[10px] font-black text-content-heading uppercase tracking-[0.2em]">{t('footer.event_info')}</h4>
            <ul className="space-y-3 text-sm text-content-muted">
              <li className="flex items-center gap-2.5">
                <div className="w-7 h-7 bg-yellow-500/10 rounded-lg flex items-center justify-center flex-shrink-0">
                  <Calendar className="w-3.5 h-3.5 text-yellow-500" />
                </div>
                {footerDate}
              </li>
              <li className="flex items-center gap-2.5">
                <div className="w-7 h-7 bg-yellow-500/10 rounded-lg flex items-center justify-center flex-shrink-0">
                  <MapPin className="w-3.5 h-3.5 text-yellow-500" />
                </div>
                {t('footer.location')}
              </li>
              <li className="flex items-center gap-2.5">
                <div className="w-7 h-7 bg-yellow-500/10 rounded-lg flex items-center justify-center flex-shrink-0">
                  <Trophy className="w-3.5 h-3.5 text-yellow-500" />
                </div>
                {t('footer.divisions')}
              </li>
            </ul>
          </div>

          {/* ── Support / Legal ── */}
          <div className="md:col-span-3 space-y-4">
            <h4 className="text-[10px] font-black text-content-heading uppercase tracking-[0.2em]">{t('footer.support')}</h4>
            <ul className="space-y-2.5">
              {supportLinks.map(link => (
                <li key={link.label}>
                  <a
                    href={link.href}
                    className="text-sm text-content-muted hover:text-yellow-500 transition-colors"
                  >
                    {link.label}
                  </a>
                </li>
              ))}
              <li>
                <a
                  href="mailto:info@dtachedsports.com"
                  className="text-sm text-content-muted hover:text-yellow-500 transition-colors flex items-center gap-1.5"
                >
                  <Mail className="w-3 h-3" /> {t('footer.email')}
                </a>
              </li>
            </ul>
          </div>
        </div>

        {/* ── Bottom Bar ── */}
        <div className="mt-12 pt-6 border-t border-edge/60 flex flex-col md:flex-row justify-between items-center gap-4">
          <div className="flex items-center gap-3">
            <p className="text-[10px] text-content-muted uppercase tracking-widest">{t('footer.copyright')}</p>
            <span className="hidden md:inline text-content-muted opacity-40">•</span>
            <p className="text-[10px] text-content-muted flex items-center gap-1">
              {t('footer.built_with')} <Heart className="w-2.5 h-2.5 text-red-500 fill-red-500" /> {t('footer.in_montreal')}
            </p>
          </div>

          <div className="flex items-center gap-3">
            {/* Theme Toggle */}
            <button
              onClick={toggleTheme}
              className="flex items-center gap-1.5 bg-surface-card border border-edge rounded-full p-1 px-2"
              aria-label={t('layout.toggle_theme')}
            >
              {isDark ? <Sun className="w-3.5 h-3.5 text-yellow-500" /> : <Moon className="w-3.5 h-3.5 text-content-muted" />}
              <span className="text-[10px] font-black uppercase tracking-widest text-content-muted">{isDark ? t('layout.theme_light') : t('layout.theme_dark')}</span>
            </button>

            {/* Language Switcher */}
            <div className="flex items-center gap-2 bg-surface-card border border-edge rounded-full p-1">
              <Globe className="w-3 h-3 text-content-muted ml-2" />
              <button
                onClick={() => setLanguage('fr')}
                className={cn(
                  "px-3 py-1 rounded-full text-[10px] font-black uppercase tracking-widest transition-all",
                  language === 'fr' ? "bg-yellow-500 text-black" : "text-content-muted hover:text-content-heading"
                )}
              >
                FR
              </button>
              <button
                onClick={() => setLanguage('en')}
                className={cn(
                  "px-3 py-1 rounded-full text-[10px] font-black uppercase tracking-widest transition-all",
                  language === 'en' ? "bg-yellow-500 text-black" : "text-content-muted hover:text-content-heading"
                )}
              >
                EN
              </button>
            </div>
          </div>
        </div>
      </div>
    </footer>
  );
}
