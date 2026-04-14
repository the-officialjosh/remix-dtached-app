import React, { useState, useEffect } from 'react';
import { Search, Users, Heart } from 'lucide-react';
import { api } from '../../../lib/apiService';
import { useLanguage } from '../../../lib/LanguageContext';
import type { FreeAgent } from '../../../types';

export default function FreeAgentSearch({ teamId }: { teamId: number }) {
  const { t } = useLanguage();
  const [agents, setAgents] = useState<FreeAgent[]>([]);
  const [loading, setLoading] = useState(true);
  const [filter, setFilter] = useState('');
  const [interestSent, setInterestSent] = useState<Set<number>>(new Set());

  useEffect(() => {
    api.players.getFreeAgents()
      .then((data: FreeAgent[]) => setAgents(data))
      .catch((err) => { console.warn('Failed to load free agents:', err.message); })
      .finally(() => setLoading(false));
  }, []);

  const expressInterest = async (playerId: number) => {
    try {
      await api.matching.teamInterestInPlayer(teamId, playerId);
      setInterestSent(prev => new Set(prev).add(playerId));
    } catch { /* silently handle */ }
  };

  const filtered = filter
    ? agents.filter(a => (a.position || '').toLowerCase().includes(filter.toLowerCase()) ||
        (a.name || `${a.firstName} ${a.lastName}`).toLowerCase().includes(filter.toLowerCase()))
    : agents;

  if (loading) return <div className="flex justify-center py-8"><div className="w-6 h-6 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" /></div>;

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{t('admin.fa_search.title')}</h3>
        <span className="text-[10px] text-zinc-500 font-bold uppercase tracking-widest">{agents.length} {t('admin.fa_search.available_suffix')}</span>
      </div>

      <div className="relative">
        <Search className="absolute left-4 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
        <input
          placeholder={t('admin.fa_search.search_placeholder')}
          value={filter}
          onChange={e => setFilter(e.target.value)}
          className="w-full pl-11 pr-4 py-3 bg-zinc-800 border border-zinc-700 rounded-xl text-sm text-white placeholder:text-zinc-600 focus:border-yellow-500/50 outline-none transition-colors"
        />
      </div>

      {filtered.length === 0 ? (
        <div className="text-center py-12">
          <Users className="w-12 h-12 text-zinc-700 mx-auto mb-3" />
          <p className="text-zinc-500 text-sm">{agents.length === 0 ? t('admin.fa_search.empty_none') : t('admin.fa_search.empty_filter')}</p>
        </div>
      ) : (
        <div className="space-y-2">
          {filtered.map((agent: FreeAgent) => {
            const name = agent.name || `${agent.firstName || agent.firstName || ''} ${agent.lastName || agent.lastName || ''}`.trim();
            const sent = interestSent.has(agent.id);
            return (
              <div key={agent.id} className="flex items-center justify-between bg-zinc-800/50 border border-zinc-800 px-5 py-4 rounded-xl group">
                <div className="flex items-center gap-3">
                  <div className="w-10 h-10 rounded-full bg-zinc-700 flex items-center justify-center text-[10px] font-bold text-zinc-400">
                    {agent.position || '?'}
                  </div>
                  <div>
                    <p className="text-sm font-bold text-white">{name}</p>
                    <div className="flex items-center gap-2 text-[10px] text-zinc-500">
                      {agent.city && <span>{agent.city}</span>}
                      {agent.height && <span>• {agent.height}</span>}
                      {agent.weight && <span>• {agent.weight}</span>}
                    </div>
                  </div>
                </div>
                {sent ? (
                  <span className="flex items-center gap-1.5 px-3 py-1.5 bg-green-500/10 text-green-400 text-[10px] font-bold uppercase rounded-full border border-green-500/20">
                    <Heart className="w-3 h-3" /> {t('admin.fa_search.interest_sent')}
                  </span>
                ) : (
                  <button
                    onClick={() => expressInterest(agent.id)}
                    className="flex items-center gap-1.5 px-4 py-2 bg-yellow-500/10 text-yellow-500 text-[10px] font-bold uppercase rounded-full hover:bg-yellow-500/20 transition-all border border-yellow-500/20"
                  >
                    <Heart className="w-3.5 h-3.5" /> {t('admin.fa_search.express_interest')}
                  </button>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
