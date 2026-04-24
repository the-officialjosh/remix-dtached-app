import React, { useState } from 'react';
import { Plus, Trash2, X } from 'lucide-react';
import type { Field } from '../../../types';
import type { TournamentEvent } from './EventListItem';
import { useLanguage } from '../../../lib/LanguageContext';
import { motion, AnimatePresence } from 'motion/react';

export interface FieldFormState {
  name: string;
  location: string;
  capacity: string;
  surfaceType: string;
}

interface FieldSectionProps {
  event: TournamentEvent;
  fieldForm: FieldFormState;
  setFieldForm: React.Dispatch<React.SetStateAction<FieldFormState>>;
  onAdd: (eventId: number) => void;
  onDelete: (fieldId: number, eventId: number) => void;
  confirmId?: number | null;
}

export function FieldSection({ event, fieldForm, setFieldForm, onAdd, onDelete, confirmId }: FieldSectionProps) {
  const { t } = useLanguage();
  const [adding, setAdding] = useState(false);

  const resetForm = () => setFieldForm({ name: '', location: '', capacity: '', surfaceType: 'GRASS' });
  const cancelAdd = () => {
    setAdding(false);
    resetForm();
  };
  const handleSave = () => {
    if (!fieldForm.name) return;
    onAdd(event.id);
    setAdding(false);
  };

  return (
    <div className="space-y-3">
      <div className="space-y-2">
        {event.fields && event.fields.length > 0 ? (
          event.fields.map((f: Field) => (
            <div key={f.id} className="flex items-center justify-between bg-zinc-900/50 border border-zinc-800/40 rounded-xl px-4 py-3 hover:border-zinc-700/60 transition-colors">
              <div className="flex items-baseline gap-2 min-w-0">
                <span className="text-white text-sm font-semibold truncate">{f.name}</span>
                <span className="text-zinc-500 text-xs">· {f.surfaceType}</span>
                <span className="text-zinc-600 text-xs">· cap {f.capacity ?? '—'}</span>
              </div>
              <button
                onClick={() => onDelete(f.id, event.id)}
                aria-label={confirmId === f.id ? t('admin.events.delete_confirm_arm') : t('admin.events.delete')}
                title={confirmId === f.id ? t('admin.events.delete_confirm_arm') : undefined}
                className={
                  confirmId === f.id
                    ? 'h-10 px-3 flex items-center justify-center rounded-lg bg-red-500 text-white text-[10px] font-bold uppercase tracking-wider transition-colors'
                    : 'w-10 h-10 flex items-center justify-center rounded-lg text-red-400/80 hover:text-red-400 hover:bg-red-500/10 transition-colors'
                }
              >
                {confirmId === f.id ? t('admin.events.delete_yes') : <Trash2 className="w-4 h-4" />}
              </button>
            </div>
          ))
        ) : (
          <div className="text-center py-6 text-xs text-zinc-600">{t('admin.events.fields_title')} — 0</div>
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
              <h6 className="text-[10px] font-bold text-yellow-500 uppercase tracking-widest">{t('admin.events.add_field')}</h6>
              <button onClick={cancelAdd} aria-label={t('admin.events.cancel')} className="w-7 h-7 flex items-center justify-center rounded-lg text-zinc-500 hover:text-white hover:bg-zinc-800/60 transition-colors"><X className="w-4 h-4" /></button>
            </div>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
              <div>
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider mb-1 block">{t('admin.events.field_name')} *</label>
                <input autoFocus value={fieldForm.name} onChange={e => setFieldForm({ ...fieldForm, name: e.target.value })} className="w-full bg-zinc-800/50 border border-zinc-700/40 rounded-lg px-3 py-2 text-white text-sm outline-none focus:border-yellow-500/50 transition-colors" />
              </div>
              <div>
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider mb-1 block">{t('admin.events.field_capacity')}</label>
                <input type="number" value={fieldForm.capacity} onChange={e => setFieldForm({ ...fieldForm, capacity: e.target.value })} className="w-full bg-zinc-800/50 border border-zinc-700/40 rounded-lg px-3 py-2 text-white text-sm outline-none focus:border-yellow-500/50 transition-colors" />
              </div>
              <div className="md:col-span-2">
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider mb-1 block">{t('admin.events.field_surface')}</label>
                <select value={fieldForm.surfaceType} onChange={e => setFieldForm({ ...fieldForm, surfaceType: e.target.value })} className="w-full bg-zinc-800/50 border border-zinc-700/40 rounded-lg px-3 py-2 text-white text-sm outline-none focus:border-yellow-500/50 transition-colors">
                  <option value="GRASS">{t('admin.events.surface_grass')}</option>
                  <option value="TURF">{t('admin.events.surface_turf')}</option>
                  <option value="INDOOR">{t('admin.events.surface_indoor')}</option>
                </select>
              </div>
            </div>
            <div className="flex gap-2 justify-end pt-1">
              <button onClick={cancelAdd} className="px-4 py-2 text-zinc-400 text-xs font-bold uppercase hover:text-white transition-colors">{t('admin.events.cancel')}</button>
              <button onClick={handleSave} disabled={!fieldForm.name} className="px-4 py-2 bg-yellow-500 text-black font-bold uppercase text-xs tracking-widest rounded-lg hover:bg-yellow-400 disabled:opacity-40 transition-all">{t('common.save')}</button>
            </div>
          </motion.div>
        ) : (
          <button
            key="add-trigger"
            onClick={() => setAdding(true)}
            className="w-full flex items-center justify-center gap-2 py-3 border-2 border-dashed border-zinc-800/60 rounded-xl text-zinc-500 hover:text-yellow-400 hover:border-yellow-500/40 text-xs font-bold uppercase tracking-widest transition-colors"
          >
            <Plus className="w-4 h-4" /> {t('admin.events.add_field')}
          </button>
        )}
      </AnimatePresence>
    </div>
  );
}
