import type { Team, FreeAgent } from '../../../types';
import React, { useState, useEffect } from 'react';
import { Search, MapPin, UserCheck, ShieldCheck, MailPlus, AlertCircle, ChevronLeft, ChevronRight } from 'lucide-react';
import { api } from '../../../lib/apiService';
import { useAuth } from '../../../lib/AuthContext';
import { useLanguage } from '../../../lib/LanguageContext';

export default function FreeAgentsTab({ team }: { team: Team }) {
  const { t } = useLanguage();
  const [agents, setAgents] = useState<FreeAgent[]>([]);
  const [loading, setLoading] = useState(false);
  const [interestSent, setInterestSent] = useState<Set<number>>(new Set());
  const [searchParams, setSearchParams] = useState({
    position: '',
    city: '',
    division: '',
    verifiedOnly: true
  });
  const [hasSearched, setHasSearched] = useState(false);
  const [confirmInterestId, setConfirmInterestId] = useState<number | null>(null);
  const [currentPage, setCurrentPage] = useState(1);
  const ITEMS_PER_PAGE = 10;
  const { token } = useAuth();

  const searchAgents = async () => {
    setLoading(true);
    try {
      const params = new URLSearchParams();
      if (searchParams.position) params.set('position', searchParams.position.trim().toUpperCase());
      if (!searchParams.verifiedOnly) params.set('includeUnverified', 'true');
      const apiParams: { position?: string; all?: boolean } = {};
      if (searchParams.position) apiParams.position = searchParams.position.trim().toUpperCase();
      if (!searchParams.verifiedOnly) apiParams.all = true;
      const allAgents = await api.players.getFreeAgents(apiParams);
      const filteredAgents = allAgents.filter((agent: FreeAgent) => {
        if (searchParams.city) {
          const agentCity = (agent.city || '').toLowerCase();
          if (!agentCity.includes(searchParams.city.toLowerCase())) return false;
        }
        if (searchParams.division) {
          const agentDiv = (agent.divisionName || '').toLowerCase();
          if (!agentDiv.includes(searchParams.division.toLowerCase())) return false;
        }
        return true;
      });

      setAgents(filteredAgents);
      setCurrentPage(1);
      setHasSearched(true);
    } catch {
      setAgents([]);
      setHasSearched(true);
    }
    setLoading(false);
  };

  // Auto-search on mount
  useEffect(() => { searchAgents(); }, []);

  const sendInterest = async (playerId: number) => {
    if (!token || !team?.id) return;
    try {
      await api.matching.teamInterestInPlayer(team.id, playerId);
      setInterestSent((prev) => new Set(prev).add(playerId));
      setConfirmInterestId(null);
    } catch { /* ignore */ }
  };

  if (!team) return null;
  const isLocked = team.rosterLocked || false;

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{t('coach.fa.title')}</h3>
          <p className="text-sm text-zinc-400 mt-1">{t('coach.fa.subtitle')}</p>
        </div>
      </div>

      {/* Free Agent Search */}
      <div className="bg-zinc-800/50 border border-zinc-800 p-4 rounded-xl flex flex-col md:flex-row gap-4 items-end">
        <div className="flex-1 w-full space-y-1">
          <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('coach.fa.position')}</label>
          <select
            className="w-full bg-zinc-900 border border-zinc-700 px-3 py-2 rounded-lg text-sm text-white focus:outline-none focus:border-yellow-500/50"
            value={searchParams.position}
            onChange={(e) => setSearchParams({ ...searchParams, position: e.target.value })}
          >
            <option value="">{t('filter.all_positions')}</option>
            {['QB', 'RB', 'WR', 'TE', 'OL', 'DL', 'LB', 'CB', 'S', 'K', 'P', 'ATH'].map(pos => (
              <option key={pos} value={pos}>{pos}</option>
            ))}
          </select>
        </div>
        <div className="flex-1 w-full space-y-1">
          <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('coach.fa.city')}</label>
          <div className="relative">
            <input
              type="text"
              placeholder={t('coach.fa.city_placeholder')}
              className="w-full bg-zinc-900 border border-zinc-700 px-3 py-2 pl-9 rounded-lg text-sm text-white focus:outline-none focus:border-yellow-500/50"
              value={searchParams.city}
              onChange={(e) => setSearchParams({ ...searchParams, city: e.target.value })}
            />
            <MapPin className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
          </div>
        </div>
        <div className="flex-1 w-full space-y-1">
          <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">{t('coach.fa.division')}</label>
          <select
            className="w-full bg-zinc-900 border border-zinc-700 px-3 py-2 rounded-lg text-sm text-white focus:outline-none focus:border-yellow-500/50"
            value={searchParams.division}
            onChange={(e) => setSearchParams({ ...searchParams, division: e.target.value })}
          >
            <option value="">{t('coach.fa.all_divisions')}</option>
            {['Elite', '18U', '16U', '14U', 'Flag Girls'].map(d => (
              <option key={d} value={d}>{d}</option>
            ))}
          </select>
        </div>
        <div className="flex items-center gap-2 mb-2">
          <input
            type="checkbox"
            id="verifiedOnly"
            className="w-4 h-4 accent-yellow-500 cursor-pointer"
            checked={searchParams.verifiedOnly}
            onChange={(e) => setSearchParams({ ...searchParams, verifiedOnly: e.target.checked })}
          />
          <label htmlFor="verifiedOnly" className="text-sm text-white font-bold cursor-pointer">{t('coach.fa.verified_only')}</label>
        </div>
        <button
          onClick={searchAgents}
          className="px-6 py-2 bg-yellow-500 text-black font-black uppercase text-sm rounded-lg hover:bg-yellow-400 transition-colors flex items-center justify-center gap-2 h-[42px]"
        >
          <Search className="w-4 h-4" /> {t('coach.fa.find')}
        </button>
      </div>

      {isLocked && (
        <div className="flex items-center gap-2 bg-red-500/5 border border-red-500/20 px-4 py-3 rounded-xl">
          <AlertCircle className="w-4 h-4 text-red-400 shrink-0" />
          <p className="text-sm text-red-400">{t('coach.fa.locked')}</p>
        </div>
      )}

      {loading ? (
        <div className="flex justify-center py-12">
          <div className="w-6 h-6 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
        </div>
      ) : agents.length === 0 ? (
        <div className="py-12 text-center border border-dashed border-zinc-800 rounded-2xl">
          <UserCheck className="w-12 h-12 text-zinc-700 mx-auto mb-3" />
          <p className="text-sm text-zinc-400">{hasSearched ? t('coach.fa.no_match_filter') : t('coach.fa.use_filters')}</p>
          <p className="text-[10px] text-zinc-600 uppercase tracking-widest mt-2">{t('coach.fa.only_visible')}</p>
        </div>
      ) : (
        <div className="space-y-4">
          <p className="text-xs text-zinc-500">{agents.length} {agents.length !== 1 ? t('coach.fa.player_plural') : t('coach.fa.player_single')} {t('coach.fa.found_suffix')}</p>
          <div className="space-y-2">
          {agents.slice((currentPage - 1) * ITEMS_PER_PAGE, currentPage * ITEMS_PER_PAGE).map(a => (
            <div key={a.id} className="bg-zinc-800/30 border border-zinc-800 px-5 py-4 rounded-xl hover:border-zinc-700 transition-colors flex items-center gap-4">
              <div className="w-10 h-10 bg-zinc-700 rounded-xl overflow-hidden shrink-0">
                {a.photoUrl ? <img src={a.photoUrl} alt="P" className="w-full h-full object-cover"/> : <div className="w-full h-full flex items-center justify-center font-bold text-zinc-500 text-xs">{a.firstName?.[0]}</div>}
              </div>
              <div className="flex-1 min-w-0">
                <div className="flex items-center gap-2">
                  <h4 className="font-bold text-white text-sm truncate">{a.firstName} {a.lastName}</h4>
                  <ShieldCheck className="w-3.5 h-3.5 text-green-400 shrink-0" title={t('coach.fa.verified_title')} />
                </div>
                <div className="flex items-center gap-3 mt-0.5 text-xs text-zinc-400">
                  <span className="text-yellow-500 font-bold uppercase">{a.position}</span>
                  {a.city && <span className="flex items-center gap-1"><MapPin className="w-3 h-3" />{a.city}</span>}
                  <span className="italic">{a.height || t('coach.fa.na')} / {a.weight || t('coach.fa.na')}</span>
                </div>
              </div>
              <div className="shrink-0">
                {interestSent.has(a.id) ? (
                  <span className="px-3 py-1.5 bg-green-500/10 text-green-400 font-bold text-[10px] uppercase rounded-lg border border-green-500/20">{t('coach.fa.sent')}</span>
                ) : confirmInterestId === a.id ? (
                  <div className="flex items-center gap-1.5">
                    <button onClick={() => sendInterest(a.id)} className="px-3 py-1.5 bg-yellow-500 text-zinc-950 text-[9px] font-bold uppercase rounded-lg">{t('coach.fa.yes')}</button>
                    <button onClick={() => setConfirmInterestId(null)} className="px-3 py-1.5 bg-zinc-700 text-zinc-300 text-[9px] font-bold uppercase rounded-lg">{t('coach.fa.no')}</button>
                  </div>
                ) : (
                  <button
                    disabled={isLocked}
                    onClick={() => setConfirmInterestId(a.id)}
                    className="px-4 py-1.5 bg-zinc-800 text-white font-bold text-[10px] uppercase rounded-lg hover:bg-zinc-700 flex items-center gap-1.5 border border-zinc-700 transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
                  >
                    <MailPlus className="w-3.5 h-3.5" /> {t('coach.freeagents.send_invite')}
                  </button>
                )}
              </div>
            </div>
          ))}
          </div>

          {/* Pagination */}
          {agents.length > ITEMS_PER_PAGE && (
            <div className="flex items-center justify-between pt-2">
              <button
                onClick={() => setCurrentPage(p => Math.max(1, p - 1))}
                disabled={currentPage === 1}
                className="flex items-center gap-1.5 px-4 py-2 bg-zinc-800 border border-zinc-700 text-white font-bold text-xs uppercase rounded-xl hover:bg-zinc-700 transition-colors disabled:opacity-40 disabled:cursor-not-allowed"
              >
                <ChevronLeft className="w-3.5 h-3.5" /> {t('coach.freeagents.previous')}
              </button>
              <span className="text-xs text-zinc-500">
                {t('coach.freeagents.page_info').replace('{current}', String(currentPage)).replace('{total}', String(Math.ceil(agents.length / ITEMS_PER_PAGE)))}
              </span>
              <button
                onClick={() => setCurrentPage(p => Math.min(Math.ceil(agents.length / ITEMS_PER_PAGE), p + 1))}
                disabled={currentPage >= Math.ceil(agents.length / ITEMS_PER_PAGE)}
                className="flex items-center gap-1.5 px-4 py-2 bg-zinc-800 border border-zinc-700 text-white font-bold text-xs uppercase rounded-xl hover:bg-zinc-700 transition-colors disabled:opacity-40 disabled:cursor-not-allowed"
              >
                {t('coach.freeagents.next')} <ChevronRight className="w-3.5 h-3.5" />
              </button>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
