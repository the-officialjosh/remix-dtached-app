import type { Team, FreeAgent } from '../../../types';
import React, { useState, useEffect } from 'react';
import { Search, MapPin, UserCheck, ShieldCheck, MailPlus, AlertCircle, Hash, UserPlus, X, ChevronLeft, ChevronRight } from 'lucide-react';
import { API_URL as API } from '../../../lib/api';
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

  // --- Add by Player Tag ---
  const [tagInput, setTagInput] = useState('');
  const [tagLooking, setTagLooking] = useState(false);
  const [tagPlayer, setTagPlayer] = useState<any>(null);
  const [tagError, setTagError] = useState('');
  const [tagSending, setTagSending] = useState(false);
  const [tagSent, setTagSent] = useState(false);

  const lookupByTag = async () => {
    if (!tagInput.trim()) return;
    setTagLooking(true);
    setTagError('');
    setTagPlayer(null);
    setTagSent(false);
    try {
      const res = await fetch(`${API}/players/by-tag/${encodeURIComponent(tagInput.trim().toUpperCase())}`);
      if (!res.ok) {
        throw new Error('Player not found');
      }
      setTagPlayer(await res.json());
    } catch {
      setTagError('No player found with that tag.');
    }
    setTagLooking(false);
  };

  const sendRequestByTag = async () => {
    if (!tagPlayer?.id || !token || !team?.id) return;
    setTagSending(true);
    try {
      const res = await fetch(`${API}/team-requests/${tagPlayer.id}`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${token}` },
      });
      if (!res.ok) {
        const data = await res.json().catch(() => ({}));
        throw new Error(data.message || 'Failed to send request');
      }
      setTagSent(true);
    } catch (err: unknown) {
      setTagError(err instanceof Error ? err.message : 'Failed to send request');
    }
    setTagSending(false);
  };

  const searchAgents = async () => {
    setLoading(true);
    try {
      const params = new URLSearchParams();
      if (searchParams.position) params.set('position', searchParams.position.trim().toUpperCase());
      if (!searchParams.verifiedOnly) params.set('includeUnverified', 'true');
      const query = params.toString() ? `?${params.toString()}` : '';
      const res = await fetch(`${API}/players/free-agents${query}`);
      if (!res.ok) {
        setAgents([]);
        return;
      }

      const allAgents = await res.json();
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

    const res = await fetch(`${API}/interests/team/${team.id}/player/${playerId}`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token}`,
      },
    });

    if (res.ok) {
      setInterestSent((prev) => new Set(prev).add(playerId));
      setConfirmInterestId(null);
    }
  };

  if (!team) return null;
  const isLocked = team.rosterLocked || false;

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">Free Agent Market</h3>
          <p className="text-sm text-zinc-400 mt-1">Discover unassigned, eligible players actively looking for teams.</p>
        </div>
      </div>

      {/* Recruit by Player Tag */}
      <div className="bg-zinc-800/50 border border-zinc-800 rounded-2xl p-6 space-y-4">
        <div className="flex items-center gap-2 mb-1">
          <Hash className="w-4 h-4 text-yellow-500" />
          <h4 className="text-sm font-black text-white uppercase tracking-wider">Recruit by Player Tag</h4>
        </div>
        <p className="text-xs text-zinc-500">Enter a player's unique tag to look them up and send a team request directly.</p>

        <div className="flex gap-3">
          <input
            placeholder="e.g. DTA-7F3K"
            className="flex-1 bg-zinc-900 border border-zinc-700 px-4 py-2.5 rounded-xl text-sm text-white font-mono uppercase tracking-widest placeholder:text-zinc-600 focus:outline-none focus:border-yellow-500/50"
            value={tagInput}
            onChange={e => setTagInput(e.target.value)}
            onKeyDown={e => e.key === 'Enter' && lookupByTag()}
          />
          <button
            onClick={lookupByTag}
            disabled={tagLooking || !tagInput.trim()}
            className="px-5 py-2.5 bg-yellow-500 text-black font-black text-xs uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50 flex items-center gap-2"
          >
            <Search className="w-3.5 h-3.5" />
            {tagLooking ? 'Looking...' : 'Look Up'}
          </button>
        </div>

        {tagError && (
          <div className="flex items-center gap-2 p-3 bg-red-500/10 border border-red-500/20 rounded-xl text-sm text-red-400">
            <AlertCircle className="w-4 h-4 shrink-0" /> {tagError}
          </div>
        )}

        {tagPlayer && (
          <div className="bg-zinc-900 border border-zinc-800 rounded-xl p-4 flex items-center justify-between gap-4">
            <div className="flex items-center gap-4">
              <div className="w-12 h-12 rounded-xl bg-zinc-800 overflow-hidden flex items-center justify-center shrink-0">
                {tagPlayer.photoUrl ? (
                  <img src={tagPlayer.photoUrl} alt="P" className="w-full h-full object-cover" />
                ) : (
                  <span className="font-bold text-zinc-500">{tagPlayer.firstName?.[0]}{tagPlayer.lastName?.[0]}</span>
                )}
              </div>
              <div>
                <p className="font-bold text-white">{tagPlayer.firstName} {tagPlayer.lastName}</p>
                <div className="flex gap-2 mt-1">
                  <span className="text-[10px] font-bold text-yellow-500 uppercase">{tagPlayer.position}</span>
                  {tagPlayer.city && <span className="text-[10px] text-zinc-500">{tagPlayer.city}</span>}
                </div>
              </div>
            </div>
            {tagSent ? (
              <span className="text-xs font-bold text-green-400 bg-green-500/10 border border-green-500/20 px-3 py-2 rounded-xl">Request Sent ✓</span>
            ) : (
              <button
                onClick={sendRequestByTag}
                disabled={tagSending || isLocked}
                className="flex items-center gap-2 px-4 py-2 bg-yellow-500 text-black font-black text-xs uppercase rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50"
              >
                <UserPlus className="w-3.5 h-3.5" /> {tagSending ? 'Sending...' : 'Send Request'}
              </button>
            )}
          </div>
        )}
      </div>

      {/* Free Agent Search */}
      <div className="bg-zinc-800/50 border border-zinc-800 p-4 rounded-xl flex flex-col md:flex-row gap-4 items-end">
        <div className="flex-1 w-full space-y-1">
          <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Position</label>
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
          <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">City</label>
          <div className="relative">
            <input
              type="text"
              placeholder="City name"
              className="w-full bg-zinc-900 border border-zinc-700 px-3 py-2 pl-9 rounded-lg text-sm text-white focus:outline-none focus:border-yellow-500/50"
              value={searchParams.city}
              onChange={(e) => setSearchParams({ ...searchParams, city: e.target.value })}
            />
            <MapPin className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
          </div>
        </div>
        <div className="flex-1 w-full space-y-1">
          <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-widest">Division</label>
          <select
            className="w-full bg-zinc-900 border border-zinc-700 px-3 py-2 rounded-lg text-sm text-white focus:outline-none focus:border-yellow-500/50"
            value={searchParams.division}
            onChange={(e) => setSearchParams({ ...searchParams, division: e.target.value })}
          >
            <option value="">All Divisions</option>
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
          <label htmlFor="verifiedOnly" className="text-sm text-white font-bold cursor-pointer">Verified Cards Only</label>
        </div>
        <button
          onClick={searchAgents}
          className="px-6 py-2 bg-yellow-500 text-black font-black uppercase text-sm rounded-lg hover:bg-yellow-400 transition-colors flex items-center justify-center gap-2 h-[42px]"
        >
          <Search className="w-4 h-4" /> Find
        </button>
      </div>

      {isLocked && (
        <div className="flex items-center gap-2 bg-red-500/5 border border-red-500/20 px-4 py-3 rounded-xl">
          <AlertCircle className="w-4 h-4 text-red-400 shrink-0" />
          <p className="text-sm text-red-400">Roster is locked. You cannot recruit or send interest to free agents right now.</p>
        </div>
      )}

      {loading ? (
        <div className="flex justify-center py-12">
          <div className="w-6 h-6 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
        </div>
      ) : agents.length === 0 ? (
        <div className="py-12 text-center border border-dashed border-zinc-800 rounded-2xl">
          <UserCheck className="w-12 h-12 text-zinc-700 mx-auto mb-3" />
          <p className="text-sm text-zinc-400">{hasSearched ? 'No free agents matched your filters.' : 'Use the filters above to discover players.'}</p>
          <p className="text-[10px] text-zinc-600 uppercase tracking-widest mt-2">Only unattached, visible players are shown.</p>
        </div>
      ) : (
        <div className="space-y-4">
          <p className="text-xs text-zinc-500">{agents.length} player{agents.length !== 1 ? 's' : ''} found</p>
          <div className="space-y-2">
          {agents.slice((currentPage - 1) * ITEMS_PER_PAGE, currentPage * ITEMS_PER_PAGE).map(a => (
            <div key={a.id} className="bg-zinc-800/30 border border-zinc-800 px-5 py-4 rounded-xl hover:border-zinc-700 transition-colors flex items-center gap-4">
              <div className="w-10 h-10 bg-zinc-700 rounded-xl overflow-hidden shrink-0">
                {a.photoUrl ? <img src={a.photoUrl} alt="P" className="w-full h-full object-cover"/> : <div className="w-full h-full flex items-center justify-center font-bold text-zinc-500 text-xs">{a.firstName?.[0]}</div>}
              </div>
              <div className="flex-1 min-w-0">
                <div className="flex items-center gap-2">
                  <h4 className="font-bold text-white text-sm truncate">{a.firstName} {a.lastName}</h4>
                  <ShieldCheck className="w-3.5 h-3.5 text-green-400 shrink-0" title="Verified Player" />
                </div>
                <div className="flex items-center gap-3 mt-0.5 text-xs text-zinc-400">
                  <span className="text-yellow-500 font-bold uppercase">{a.position}</span>
                  {a.city && <span className="flex items-center gap-1"><MapPin className="w-3 h-3" />{a.city}</span>}
                  <span className="italic">{a.height || 'N/A'} / {a.weight || 'N/A'}</span>
                </div>
              </div>
              <div className="shrink-0">
                {interestSent.has(a.id) ? (
                  <span className="px-3 py-1.5 bg-green-500/10 text-green-400 font-bold text-[10px] uppercase rounded-lg border border-green-500/20">Sent</span>
                ) : confirmInterestId === a.id ? (
                  <div className="flex items-center gap-1.5">
                    <button onClick={() => sendInterest(a.id)} className="px-3 py-1.5 bg-yellow-500 text-zinc-950 text-[9px] font-bold uppercase rounded-lg">Yes</button>
                    <button onClick={() => setConfirmInterestId(null)} className="px-3 py-1.5 bg-zinc-700 text-zinc-300 text-[9px] font-bold uppercase rounded-lg">No</button>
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
