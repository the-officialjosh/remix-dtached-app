import React, { useState, useEffect, useCallback, useRef } from 'react';
import { api } from '../../../lib/api';
import { useLanguage } from '../../../lib/LanguageContext';
import { History, RotateCcw, Trash2, Filter, ChevronLeft, ChevronRight, Loader2 } from 'lucide-react';
import { motion } from 'motion/react';

interface AuditEntry {
  id: number;
  entityType: string;
  entityId: number;
  action: string;
  performedBy: number | null;
  description: string | null;
  createdAt: string;
}

interface PageData {
  content: AuditEntry[];
  totalPages: number;
  totalElements: number;
  number: number;
}

type Tab = 'log' | 'trash';

export default function AuditLogPanel() {
  const { t } = useLanguage();
  const [tab, setTab] = useState<Tab>('log');
  const [data, setData] = useState<PageData | null>(null);
  const [filter, setFilter] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [restoring, setRestoring] = useState<number | null>(null);

  const requestId = useRef(0);
  const loadData = useCallback(async () => {
    const id = ++requestId.current;
    setLoading(true);
    try {
      const params = { page, size: 15, entityType: filter || undefined };
      const result = tab === 'log'
        ? await api.audit.getLog(params)
        : await api.audit.getTrash(params);
      if (id === requestId.current) setData(result as PageData);
    } catch {
      if (id === requestId.current) setData(null);
    } finally {
      if (id === requestId.current) setLoading(false);
    }
  }, [tab, page, filter]);

  useEffect(() => { void loadData(); }, [loadData]);

  const handleRestore = async (entry: AuditEntry) => {
    setRestoring(entry.id);
    try {
      await api.audit.restore(entry.entityType.toLowerCase(), entry.entityId);
      loadData();
    } catch {
      // Error handling
    } finally {
      setRestoring(null);
    }
  };

  const actionColor = (action: string) => {
    switch (action) {
      case 'DELETE': return 'text-red-400 bg-red-500/10';
      case 'RESTORE': return 'text-green-400 bg-green-500/10';
      case 'UPDATE': return 'text-blue-400 bg-blue-500/10';
      case 'CREATE': return 'text-yellow-400 bg-yellow-500/10';
      default: return 'text-zinc-400 bg-zinc-700/50';
    }
  };

  const entityTypes = ['PLAYERS', 'TEAMS', 'TOURNAMENT_EVENTS', 'USERS', 'COACH_APPLICATIONS', 'ONBOARDING_REQUESTS', 'GAMES'];

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-3">
          <History className="w-5 h-5 text-yellow-500" />
          <h2 className="text-white text-lg font-bold">{t('admin.audit.title')}</h2>
        </div>
      </div>

      {/* Tabs + Filter */}
      <div className="flex items-center gap-3 flex-wrap">
        <div className="flex bg-zinc-900 rounded-xl border border-zinc-800 overflow-hidden">
          <button
            onClick={() => { setTab('log'); setPage(0); }}
            className={`px-4 py-2 text-sm font-medium transition-colors ${tab === 'log' ? 'bg-yellow-500 text-black' : 'text-zinc-400 hover:text-white'}`}
          >
            {t('admin.audit.activity_log')}
          </button>
          <button
            onClick={() => { setTab('trash'); setPage(0); }}
            className={`px-4 py-2 text-sm font-medium transition-colors flex items-center gap-1.5 ${tab === 'trash' ? 'bg-yellow-500 text-black' : 'text-zinc-400 hover:text-white'}`}
          >
            <Trash2 className="w-3.5 h-3.5" /> {t('admin.audit.trash')}
          </button>
        </div>

        <div className="flex items-center gap-2">
          <Filter className="w-4 h-4 text-zinc-500" />
          <select
            value={filter}
            onChange={e => { setFilter(e.target.value); setPage(0); }}
            className="bg-zinc-900 border border-zinc-800 rounded-xl px-3 py-1.5 text-sm text-zinc-300 focus:outline-none focus:border-yellow-500"
          >
            <option value="">{t('admin.audit.all_types')}</option>
            {entityTypes.map(type => (
              <option key={type} value={type}>{type.replace('_', ' ')}</option>
            ))}
          </select>
        </div>
      </div>

      {/* Table */}
      {loading ? (
        <div className="flex justify-center py-10">
          <Loader2 className="w-6 h-6 animate-spin text-yellow-500" />
        </div>
      ) : !data || data.content.length === 0 ? (
        <div className="text-center py-10 text-zinc-500 text-sm">
          {tab === 'trash' ? t('admin.audit.no_deleted') : t('admin.audit.no_activity')}
        </div>
      ) : (
        <div className="bg-zinc-900/50 border border-zinc-800 rounded-2xl overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="border-b border-zinc-800">
                  <th className="text-left px-4 py-3 text-zinc-500 font-medium">{t('admin.audit.col_action')}</th>
                  <th className="text-left px-4 py-3 text-zinc-500 font-medium">{t('admin.audit.col_entity')}</th>
                  <th className="text-left px-4 py-3 text-zinc-500 font-medium">{t('admin.audit.col_id')}</th>
                  <th className="text-left px-4 py-3 text-zinc-500 font-medium">{t('admin.audit.col_description')}</th>
                  <th className="text-left px-4 py-3 text-zinc-500 font-medium">{t('admin.audit.col_when')}</th>
                  {tab === 'trash' && <th className="text-left px-4 py-3 text-zinc-500 font-medium">{t('admin.audit.col_restore')}</th>}
                </tr>
              </thead>
              <tbody>
                {data.content.map(entry => (
                  <motion.tr
                    key={entry.id}
                    initial={{ opacity: 0 }}
                    animate={{ opacity: 1 }}
                    className="border-b border-zinc-800/50 hover:bg-zinc-800/30 transition-colors"
                  >
                    <td className="px-4 py-3">
                      <span className={`px-2 py-0.5 text-xs font-bold rounded-md ${actionColor(entry.action)}`}>
                        {entry.action}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-zinc-300 font-medium">{entry.entityType}</td>
                    <td className="px-4 py-3 text-zinc-500 font-mono">#{entry.entityId}</td>
                    <td className="px-4 py-3 text-zinc-400 max-w-xs truncate">{entry.description || '—'}</td>
                    <td className="px-4 py-3 text-zinc-500 whitespace-nowrap">
                      {new Date(entry.createdAt).toLocaleDateString()} {new Date(entry.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                    </td>
                    {tab === 'trash' && (
                      <td className="px-4 py-3">
                        <button
                          onClick={() => handleRestore(entry)}
                          disabled={restoring === entry.id}
                          className="flex items-center gap-1 px-2.5 py-1 bg-green-500/10 text-green-400 text-xs font-bold rounded-lg border border-green-500/20 hover:bg-green-500/20 transition-colors disabled:opacity-40"
                        >
                          {restoring === entry.id ? <Loader2 className="w-3 h-3 animate-spin" /> : <RotateCcw className="w-3 h-3" />}
                          {t('admin.audit.restore')}
                        </button>
                      </td>
                    )}
                  </motion.tr>
                ))}
              </tbody>
            </table>
          </div>

          {/* Pagination */}
          {data.totalPages > 1 && (
            <div className="flex items-center justify-between px-4 py-3 border-t border-zinc-800">
              <span className="text-zinc-500 text-xs">{data.totalElements} {t('admin.audit.total_entries')}</span>
              <div className="flex items-center gap-2">
                <button
                  onClick={() => setPage(p => Math.max(0, p - 1))}
                  disabled={page === 0}
                  className="p-1 text-zinc-500 hover:text-white disabled:opacity-30"
                >
                  <ChevronLeft className="w-4 h-4" />
                </button>
                <span className="text-zinc-400 text-xs">{t('admin.audit.page_of')} {page + 1} / {data.totalPages}</span>
                <button
                  onClick={() => setPage(p => Math.min(data.totalPages - 1, p + 1))}
                  disabled={page >= data.totalPages - 1}
                  className="p-1 text-zinc-500 hover:text-white disabled:opacity-30"
                >
                  <ChevronRight className="w-4 h-4" />
                </button>
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
