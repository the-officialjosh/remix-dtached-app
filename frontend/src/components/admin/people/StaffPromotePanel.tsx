import React, { useEffect, useMemo, useState } from 'react';
import { motion } from 'motion/react';
import { ShieldCheck, Search, Mail } from 'lucide-react';
import { api } from '../../../lib/api';
import { useLanguage } from '../../../lib/LanguageContext';
import { useToast } from '../../../hooks/useToast';
import { ROLE_FOR_SEGMENT } from './segments';
import type { AdminUser } from '../../../types';

interface StaffPromotePanelProps {
  users: AdminUser[];
  onPromoted: () => void;
}

/**
 * Inline affordance rendered above the Staff segment of the People hub so
 * admins can promote any COACH/PLAYER to STAFF without leaving the page.
 * Delegates to {@code PUT /api/admin/users/{id}/role}, which triggers the
 * staff onboarding email pipeline landed in M.10 (#879).
 *
 * <p>Kept as a standalone component so the promotion surface can later be
 * reused (e.g. onboarding wizard) without pulling the entire PeopleHub in.
 */
export default function StaffPromotePanel({ users, onPromoted }: StaffPromotePanelProps) {
  const { t } = useLanguage();
  const { showToast, ToastOverlay } = useToast();
  const [query, setQuery] = useState('');
  const [busyUserId, setBusyUserId] = useState<number | null>(null);
  const [pool, setPool] = useState<AdminUser[]>(users);

  useEffect(() => { setPool(users); }, [users]);

  const candidates = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return [] as AdminUser[];
    return pool
      .filter(u => u.role !== ROLE_FOR_SEGMENT.staff && u.role !== ROLE_FOR_SEGMENT.admins)
      .filter(u => {
        const haystack = `${u.firstName || ''} ${u.lastName || ''} ${u.email || ''}`.toLowerCase();
        return haystack.includes(q);
      })
      .slice(0, 6);
  }, [pool, query]);

  // If the admin searches for someone not in the already-loaded "staff-segment"
  // slice, fall back to a server-side lookup (getUsers supports ?search=).
  useEffect(() => {
    const q = query.trim();
    if (q.length < 2) return;
    const localHit = candidates.length > 0;
    if (localHit) return;
    let cancelled = false;
    const handle = setTimeout(() => {
      api.admin.getUsers({ search: q })
        .then((data: AdminUser[]) => { if (!cancelled) setPool(data); })
        .catch(() => { /* silent — panel stays empty */ });
    }, 250);
    return () => { cancelled = true; clearTimeout(handle); };
  }, [query, candidates.length]);

  const promote = async (u: AdminUser) => {
    const displayName = `${u.firstName || ''} ${u.lastName || ''}`.trim() || u.email || String(u.id);
    if (!confirm(t('admin.people.promote_staff_confirm').replace('{name}', displayName))) return;
    setBusyUserId(u.id);
    try {
      await api.admin.changeUserRole(u.id, { role: ROLE_FOR_SEGMENT.staff });
      showToast(t('admin.people.promote_staff_success'));
      setQuery('');
      onPromoted();
    } catch {
      showToast(t('admin.people.promote_staff_failed'), 'error');
    } finally {
      setBusyUserId(null);
    }
  };

  return (
    <motion.div
      initial={{ opacity: 0, y: -4 }}
      animate={{ opacity: 1, y: 0 }}
      className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-4 space-y-3"
    >
      {ToastOverlay}
      <div className="flex items-center gap-2">
        <div className="p-1.5 bg-cyan-500/10 border border-cyan-500/20 rounded-lg">
          <ShieldCheck className="w-3.5 h-3.5 text-cyan-400" />
        </div>
        <div>
          <p className="text-[11px] text-white font-bold uppercase tracking-widest">{t('admin.people.promote_staff_title')}</p>
          <p className="text-[10px] text-zinc-500 mt-0.5">{t('admin.people.promote_staff_subtitle')}</p>
        </div>
      </div>

      <div className="relative">
        <Search className="w-3.5 h-3.5 text-zinc-500 absolute left-3 top-1/2 -translate-y-1/2" />
        <input
          value={query}
          onChange={e => setQuery(e.target.value)}
          placeholder={t('admin.people.promote_staff_search')}
          className="w-full bg-zinc-950/60 border border-zinc-800 rounded-xl pl-9 pr-3 py-2 text-xs text-white placeholder:text-zinc-600 focus:border-cyan-500/40 focus:outline-none"
        />
      </div>

      {query.trim().length >= 2 && (
        <div className="space-y-0.5">
          {candidates.length === 0 ? (
            <p className="text-[10px] text-zinc-600 text-center py-3">{t('admin.people.promote_staff_empty')}</p>
          ) : (
            candidates.map(u => {
              const displayName = `${u.firstName || ''} ${u.lastName || ''}`.trim() || u.email;
              return (
                <div key={u.id} className="flex items-center justify-between gap-3 py-2 px-2 rounded-lg hover:bg-zinc-800/30 transition-colors">
                  <div className="flex items-center gap-2.5 min-w-0">
                    <div className="w-7 h-7 rounded-full bg-zinc-800 border border-zinc-700/60 flex items-center justify-center text-[10px] font-black text-zinc-400 shrink-0">
                      {(u.firstName || u.email || '?')[0].toUpperCase()}
                    </div>
                    <div className="min-w-0">
                      <p className="text-xs text-white font-bold truncate">{displayName}</p>
                      <p className="text-[10px] text-zinc-500 truncate flex items-center gap-1">
                        <Mail className="w-3 h-3 shrink-0" /> {u.email}
                        <span className="text-zinc-700">·</span>
                        <span className="text-zinc-500 uppercase font-black tracking-wider">{u.role}</span>
                      </p>
                    </div>
                  </div>
                  <button
                    onClick={() => promote(u)}
                    disabled={busyUserId === u.id}
                    className="px-3 py-1 bg-cyan-500/10 border border-cyan-500/30 text-cyan-400 rounded-lg text-[10px] font-bold uppercase hover:bg-cyan-500/20 disabled:opacity-50 transition-all shrink-0"
                  >
                    {busyUserId === u.id ? '…' : t('admin.people.promote_staff_cta')}
                  </button>
                </div>
              );
            })
          )}
        </div>
      )}

      <p className="text-[9px] text-zinc-600">{t('admin.people.promote_staff_hint')}</p>
    </motion.div>
  );
}
