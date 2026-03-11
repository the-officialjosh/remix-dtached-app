import { Trophy, Instagram, Mail, Calendar, MapPin, Globe } from 'lucide-react';
import { useLanguage } from '../../lib/LanguageContext';
import { cn } from '../../lib/utils';
import { useFeatureFlags } from '../../lib/useFeatureFlags';

export default function Footer({ publishedEvents = [] }: { publishedEvents?: any[] }) {
  const { language, setLanguage, t } = useLanguage();
  const flags = useFeatureFlags();

  // Derive event date from published events
  const FR_MONTHS = ['', 'Janvier', 'Février', 'Mars', 'Avril', 'Mai', 'Juin', 'Juillet', 'Août', 'Septembre', 'Octobre', 'Novembre', 'Décembre'];
  const EN_MONTHS = ['', 'January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'];

  const getFooterDate = () => {
    // Find earliest start and latest end across all published events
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
    { key: 'nav.leaderboard', flag: 'leaderboard' as const },
    { key: 'nav.standings', flag: 'standings' as const },
    { key: 'nav.schedule', flag: 'schedule' as const },
    { key: 'nav.livestream', flag: 'livestream' as const },
    { key: 'nav.register', flag: 'events' as const },
  ].filter(link => flags[link.flag]);

  return (
    <footer className="bg-zinc-950 border-t border-zinc-800 mt-20 pb-24 md:pb-0">
      <div className="max-w-7xl mx-auto px-6 py-12">
        <div className="grid grid-cols-1 md:grid-cols-4 gap-10">
          {/* Brand */}
          <div className="md:col-span-2 space-y-4">
            <img src="/logo.png" alt="Dtached" style={{ width: '140px', height: 'auto' }} />
            <div className="flex gap-3 pt-2">
              <a href="#" className="w-9 h-9 bg-zinc-800 rounded-full flex items-center justify-center hover:bg-yellow-500 hover:text-black text-zinc-500 transition-all">
                <Instagram className="w-4 h-4" />
              </a>
              <a href="#" className="w-9 h-9 bg-zinc-800 rounded-full flex items-center justify-center hover:bg-yellow-500 hover:text-black text-zinc-500 transition-all">
                <Mail className="w-4 h-4" />
              </a>
            </div>
          </div>

          {/* Links */}
          <div className="space-y-4">
            <h4 className="text-xs font-black text-white uppercase tracking-widest">{t('footer.quick_links')}</h4>
            <ul className="space-y-2">
              {quickLinks.map(link => (
                <li key={link.key}>
                  <span className="text-sm text-zinc-500 hover:text-yellow-500 transition-colors cursor-pointer">{t(link.key)}</span>
                </li>
              ))}
            </ul>
          </div>

          {/* Info */}
          <div className="space-y-4">
            <h4 className="text-xs font-black text-white uppercase tracking-widest">{t('footer.event_info')}</h4>
            <ul className="space-y-3 text-sm text-zinc-500">
              <li className="flex items-center gap-2"><Calendar className="w-4 h-4 text-yellow-500" /> {footerDate}</li>
              <li className="flex items-center gap-2"><MapPin className="w-4 h-4 text-yellow-500" /> {t('footer.location')}</li>
              <li className="flex items-center gap-2"><Trophy className="w-4 h-4 text-yellow-500" /> {t('footer.divisions')}</li>
            </ul>
          </div>
        </div>

        {/* Bottom */}
        <div className="mt-12 pt-6 border-t border-zinc-800 flex flex-col md:flex-row justify-between items-center gap-4">
          <p className="text-[10px] text-zinc-600 uppercase tracking-widest">{t('footer.copyright')}</p>
          <div className="flex items-center gap-4">
            <div className="flex items-center gap-2 bg-zinc-900 border border-zinc-800 rounded-full p-1">
              <Globe className="w-3 h-3 text-zinc-500 ml-2" />
              <button
                onClick={() => setLanguage('fr')}
                className={cn(
                  "px-3 py-1 rounded-full text-[10px] font-black uppercase tracking-widest transition-all",
                  language === 'fr' ? "bg-yellow-500 text-black" : "text-zinc-500 hover:text-white"
                )}
              >
                FR
              </button>
              <button
                onClick={() => setLanguage('en')}
                className={cn(
                  "px-3 py-1 rounded-full text-[10px] font-black uppercase tracking-widest transition-all",
                  language === 'en' ? "bg-yellow-500 text-black" : "text-zinc-500 hover:text-white"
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
