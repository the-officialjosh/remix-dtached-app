import type { RosterMovement } from "../../../types";
import React, { useState, useEffect } from 'react';
import { ArrowRightLeft, ArrowUpRight, ArrowDownRight, RefreshCw, User, Shield } from 'lucide-react';
import { api } from '../../../lib/api';
import { useLanguage } from '../../../lib/LanguageContext';

export default function RosterMovementLog() {
  const { t } = useLanguage();
  const [movements, setMovements] = useState<RosterMovement[]>([]);
  const [loading, setLoading] = useState(true);
  const [filter, setFilter] = useState<'ALL' | 'JOIN' | 'RELEASE'>('ALL');

  const load = () => {
    setLoading(true);
    api.admin.getRosterMovements()
      .then((data: RosterMovement[]) => { setMovements(data); setLoading(false); })
      .catch((err) => { console.warn('Failed to load roster movements:', err.message); setLoading(false); });
  };

  useEffect(() => { load(); }, []);

  const filtered = filter === 'ALL' ? movements : movements.filter(m => m.movementType === filter);

  const typeIcon = (type: string) => {
    if (type === 'JOIN') return <ArrowUpRight className="w-4 h-4 text-green-400" />;
    if (type === 'RELEASE') return <ArrowDownRight className="w-4 h-4 text-red-400" />;
    return <ArrowRightLeft className="w-4 h-4 text-blue-400" />;
  };

  const typeBadge = (type: string) => {
    const colors: Record<string, string> = {
      'JOIN': 'bg-green-500/10 text-green-400',
      'RELEASE': 'bg-red-500/10 text-red-400',
      'TRANSFER_IN': 'bg-blue-500/10 text-blue-400',
      'TRANSFER_OUT': 'bg-orange-500/10 text-orange-400',
    };
    return colors[type] || 'bg-zinc-800 text-zinc-400';
  };

  const sourceBadge = (source: string) => {
    const labels: Record<string, string> = {
      'INVITE_CODE': 'Invite Code',
      'COACH_REQUEST': 'Coach Request',
      'PLAYER_REQUEST': 'Player Request',
      'MATCH_APPROVAL': 'Mutual Interest',
      'ADMIN_OVERRIDE': 'Admin Override',
      'COACH_RELEASE': 'Released by Staff',
    };
    return labels[source] || source;
  };

  if (loading) return (
    <div className="flex justify-center py-12">
      <div className="w-6 h-6 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
    </div>
  );

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h3 className="text-xl font-bold text-white italic uppercase tracking-tighter">{t('admin.roster_log.title')}</h3>
          <p className="text-xs text-zinc-500 mt-1">{t('admin.roster_log.subtitle')}</p>
        </div>
        <button onClick={load} className="text-zinc-500 hover:text-white transition-colors"><RefreshCw className="w-4 h-4" /></button>
      </div>

      <div className="flex gap-2">
        {(['ALL', 'JOIN', 'RELEASE'] as const).map(f => (
          <button
            key={f}
            onClick={() => setFilter(f)}
            className={`px-4 py-1.5 text-[10px] font-bold uppercase rounded-lg transition-all ${
              filter === f ? 'bg-yellow-500 text-black' : 'bg-zinc-800 text-zinc-400 hover:text-white'
            }`}
          >
            {f === 'ALL' ? `All (${movements.length})` : `${f} (${movements.filter(m => m.movementType === f).length})`}
          </button>
        ))}
      </div>

      {filtered.length === 0 ? (
        <div className="text-center py-12 border border-dashed border-zinc-800 rounded-2xl">
          <ArrowRightLeft className="w-10 h-10 text-zinc-700 mx-auto mb-3" />
          <p className="text-zinc-500 text-sm">{t('admin.roster_log.no_movements')}</p>
        </div>
      ) : (
        <div className="space-y-2">
          {filtered.map((m: RosterMovement) => (
            <div key={m.id} className="bg-zinc-800/50 border border-zinc-800 p-4 rounded-xl flex items-center justify-between gap-4">
              <div className="flex items-center gap-3">
                <div className="w-9 h-9 rounded-lg bg-zinc-900 flex items-center justify-center shrink-0">
                  {typeIcon(m.movementType)}
                </div>
                <div>
                  <div className="flex items-center gap-2 flex-wrap">
                    <span className="font-bold text-white text-sm">{m.playerName || t('admin.roster_log.unknown_player')}</span>
                    <span className={`text-[9px] font-bold uppercase px-2 py-0.5 rounded ${typeBadge(m.movementType)}`}>{m.movementType}</span>
                    <span className="text-[9px] text-zinc-500 bg-zinc-900 px-2 py-0.5 rounded">{sourceBadge(m.source)}</span>
                  </div>
                  <div className="flex items-center gap-2 mt-1 text-[10px] text-zinc-500">
                    <Shield className="w-3 h-3" />
                    <span>{m.teamName || t('admin.roster_log.unknown_team')}</span>
                    {m.performedByName && (
                      <>
                        <span className="text-zinc-700">•</span>
                        <User className="w-3 h-3" />
                        <span>{t('admin.roster_log.by')} {m.performedByName}</span>
                      </>
                    )}
                    {m.previousTeamName && (
                      <>
                        <span className="text-zinc-700">•</span>
                        <span>{t('admin.roster_log.from')} {m.previousTeamName}</span>
                      </>
                    )}
                  </div>
                  {m.notes && <p className="text-[10px] text-zinc-600 mt-1 italic">{m.notes}</p>}
                </div>
              </div>
              <span className="text-[10px] text-zinc-600 whitespace-nowrap shrink-0">
                {m.createdAt ? new Date(m.createdAt).toLocaleString() : '—'}
              </span>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
