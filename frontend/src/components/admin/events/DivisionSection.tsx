import { isPresent } from '../../../lib/utils';
import React, { useState } from 'react';
import { Plus, Trash2, X } from 'lucide-react';
import type { Division } from '../../../types';
import type { TournamentEvent } from './EventListItem';
import { useLanguage } from '../../../lib/LanguageContext';
import { motion, AnimatePresence } from 'motion/react';

export interface DivisionFormState {
  name: string;
  nameFr: string;
  ageGroup: string;
  maxTeams: string;
  format: string;
}

interface DivisionSectionProps {
  event: TournamentEvent;
  divForm: DivisionFormState;
  setDivForm: React.Dispatch<React.SetStateAction<DivisionFormState>>;
  onAdd: (eventId: number) => void;
  onDelete: (divisionId: number, eventId: number) => void;
  confirmId?: number | null;
}

export function DivisionSection({ event, divForm, setDivForm, onAdd, onDelete, confirmId }: DivisionSectionProps) {
  const { t } = useLanguage();
  const [adding, setAdding] = useState(false);

  const resetForm = () => setDivForm({ name: '', nameFr: '', ageGroup: '', maxTeams: '', format: '' });
  const cancelAdd = () => {
    setAdding(false);
    resetForm();
  };
  const handleSave = () => {
    if (!divForm.name) return;
    onAdd(event.id);
    setAdding(false);
  };

  return (
    <div className="space-y-3">
      <div className="space-y-2">
        {event.divisions && event.divisions.length > 0 ? (
          event.divisions.map((d: Division) => (
            <div key={d.id} className="flex items-center justify-between bg-zinc-900/50 border border-zinc-800/40 rounded-xl px-4 py-3 hover:border-zinc-700/60 transition-colors">
              <div className="flex items-baseline gap-2 min-w-0">
                <span className="text-white text-sm font-semibold truncate">{d.name}</span>
                {d.ageGroup && <span className="text-zinc-500 text-xs">· {d.ageGroup}</span>}
                {isPresent(d.maxTeams) && <span className="text-zinc-600 text-xs">· max {d.maxTeams}</span>}
              </div>
              <button
                onClick={() => onDelete(d.id, event.id)}
                aria-label={confirmId === d.id ? t('admin.events.delete_confirm_arm') : t('admin.events.delete')}
                title={confirmId === d.id ? t('admin.events.delete_confirm_arm') : undefined}
                className={
                  confirmId === d.id
                    ? 'h-10 px-3 flex items-center justify-center rounded-lg bg-red-500 text-white text-[10px] font-bold uppercase tracking-wider transition-colors'
                    : 'w-10 h-10 flex items-center justify-center rounded-lg text-red-400/80 hover:text-red-400 hover:bg-red-500/10 transition-colors'
                }
              >
                {confirmId === d.id ? t('admin.events.delete_yes') : <Trash2 className="w-4 h-4" />}
              </button>
            </div>
          ))
        ) : (
          <div className="text-center py-6 text-xs text-zinc-600">{t('admin.events.divisions_title')} — 0</div>
        )}
      </div>

      <AnimatePresence initial={false}>
        {adding ? (
          <motion.div
            key="add-card"
            initial={{ opacity: 0, y: -6 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -6 }}
            transition={{ duration: 0.18 }}
            className="bg-zinc-900/60 border border-yellow-500/20 rounded-xl p-4 space-y-3"
          >
            <div className="flex items-center justify-between">
              <h6 className="text-[10px] font-bold text-yellow-500 uppercase tracking-widest">{t('admin.events.add_division')}</h6>
              <button onClick={cancelAdd} aria-label={t('admin.events.cancel')} className="w-7 h-7 flex items-center justify-center rounded-lg text-zinc-500 hover:text-white hover:bg-zinc-800/60 transition-colors"><X className="w-4 h-4" /></button>
            </div>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
              <div>
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider mb-1 block">{t('admin.events.division_name')} *</label>
                <input autoFocus value={divForm.name} onChange={e => setDivForm({ ...divForm, name: e.target.value })} className="w-full bg-zinc-800/50 border border-zinc-700/40 rounded-lg px-3 py-2 text-white text-sm outline-none focus:border-yellow-500/50 transition-colors" />
              </div>
              <div>
                <label className="text-[10px] text-blue-400/60 uppercase font-bold tracking-wider mb-1 block">FR</label>
                <input value={divForm.nameFr} onChange={e => setDivForm({ ...divForm, nameFr: e.target.value })} className="w-full bg-zinc-800/50 border border-zinc-700/40 rounded-lg px-3 py-2 text-white text-sm outline-none focus:border-yellow-500/50 transition-colors placeholder:text-blue-400/30" />
              </div>
              <div>
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider mb-1 block">{t('admin.events.age_group')}</label>
                <input value={divForm.ageGroup} onChange={e => setDivForm({ ...divForm, ageGroup: e.target.value })} className="w-full bg-zinc-800/50 border border-zinc-700/40 rounded-lg px-3 py-2 text-white text-sm outline-none focus:border-yellow-500/50 transition-colors" />
              </div>
              <div>
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider mb-1 block">{t('event.field.max_teams')}</label>
                <input type="number" value={divForm.maxTeams} onChange={e => setDivForm({ ...divForm, maxTeams: e.target.value })} className="w-full bg-zinc-800/50 border border-zinc-700/40 rounded-lg px-3 py-2 text-white text-sm outline-none focus:border-yellow-500/50 transition-colors" />
              </div>
            </div>
            <div className="flex gap-2 justify-end pt-1">
              <button onClick={cancelAdd} className="px-4 py-2 text-zinc-400 text-xs font-bold uppercase hover:text-white transition-colors">{t('admin.events.cancel')}</button>
              <button onClick={handleSave} disabled={!divForm.name} className="px-4 py-2 bg-yellow-500 text-black font-bold uppercase text-xs tracking-widest rounded-lg hover:bg-yellow-400 disabled:opacity-40 transition-all">{t('common.save')}</button>
            </div>
          </motion.div>
        ) : (
          <button
            key="add-trigger"
            onClick={() => setAdding(true)}
            className="w-full flex items-center justify-center gap-2 py-3 border-2 border-dashed border-zinc-800/60 rounded-xl text-zinc-500 hover:text-yellow-400 hover:border-yellow-500/40 text-xs font-bold uppercase tracking-widest transition-colors"
          >
            <Plus className="w-4 h-4" /> {t('admin.events.add_division')}
          </button>
        )}
      </AnimatePresence>
    </div>
  );
}
