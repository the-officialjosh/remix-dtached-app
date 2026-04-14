import React from 'react';
import { Plus, Trash2 } from 'lucide-react';
import type { Field } from '../../../types';
import type { TournamentEvent } from './EventListItem';
import { useLanguage } from '../../../lib/LanguageContext';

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
}

export function FieldSection({ event, fieldForm, setFieldForm, onAdd, onDelete }: FieldSectionProps) {
  const { t } = useLanguage();
  return (
    <div>
      <div className="flex items-center gap-2 mb-3">
        <div className="w-1 h-4 bg-green-500/40 rounded-full" />
        <h5 className="text-[11px] font-bold text-zinc-400 uppercase tracking-widest">{t('admin.events.fields_title')}</h5>
        <span className="text-[10px] text-zinc-600 bg-zinc-800/50 px-1.5 py-0.5 rounded">{event.fields?.length ?? 0}</span>
      </div>
      <div className="space-y-1.5">
        {event.fields?.map((f: Field) => (
          <div key={f.id} className="flex items-center justify-between bg-zinc-900/40 border border-zinc-800/30 rounded-xl px-4 py-2.5 group hover:border-zinc-700/40 transition-colors">
            <span className="text-white text-sm font-medium">{f.name} <span className="text-zinc-500 font-normal text-xs">{f.surfaceType} · Cap: {f.capacity ?? '—'}</span></span>
            <button onClick={() => onDelete(f.id, event.id)} className="text-red-400/60 hover:text-red-400 opacity-0 group-hover:opacity-100 transition-all"><Trash2 className="w-3.5 h-3.5" /></button>
          </div>
        ))}
      </div>
      <div className="flex gap-2 mt-3">
        <input placeholder={t('admin.events.field_name')} value={fieldForm.name} onChange={e => setFieldForm({ ...fieldForm, name: e.target.value })} className="flex-1 bg-zinc-900/50 border border-zinc-800/40 rounded-lg px-3 py-1.5 text-white text-xs outline-none focus:border-yellow-500/50 transition-colors placeholder:text-zinc-600" />
        <input type="number" placeholder={t('admin.events.field_capacity')} value={fieldForm.capacity} onChange={e => setFieldForm({ ...fieldForm, capacity: e.target.value })} className="w-24 bg-zinc-900/50 border border-zinc-800/40 rounded-lg px-3 py-1.5 text-white text-xs outline-none focus:border-yellow-500/50 transition-colors placeholder:text-zinc-600" />
        <button onClick={() => onAdd(event.id)} disabled={!fieldForm.name} className="px-3 py-1.5 bg-yellow-500 text-black font-bold text-xs rounded-lg hover:bg-yellow-400 disabled:opacity-40 transition-all shadow-[0_0_10px_rgba(234,179,8,0.1)] hover:shadow-[0_0_15px_rgba(234,179,8,0.2)]"><Plus className="w-3.5 h-3.5" /></button>
      </div>
    </div>
  );
}
