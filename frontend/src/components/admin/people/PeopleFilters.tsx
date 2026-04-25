import React from 'react';
import { Search, RefreshCw } from 'lucide-react';
import { motion } from 'motion/react';
import { useLanguage } from '../../../lib/LanguageContext';

export interface SelectFilterField {
  type: 'select';
  key: string;
  label: string;
  value: string;
  onChange: (next: string) => void;
  options: { value: string; label: string }[];
}

export type FilterField = SelectFilterField;

interface PeopleFiltersProps {
  searchValue: string;
  onSearchChange: (next: string) => void;
  onSearchSubmit?: () => void;
  searchPlaceholder?: string;
  fields: FilterField[];
  onRefresh?: () => void;
}

export function PeopleFilters({
  searchValue,
  onSearchChange,
  onSearchSubmit,
  searchPlaceholder,
  fields,
  onRefresh,
}: PeopleFiltersProps) {
  const { t } = useLanguage();

  return (
    <motion.div
      initial={{ opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ delay: 0.05 }}
      className="flex items-center gap-3 flex-wrap bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-3"
    >
      <div className="relative flex-1 min-w-[200px]">
        <label htmlFor="people-search-input" className="sr-only">
          {t('admin.people.search_label')}
        </label>
        <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500" />
        <input
          id="people-search-input"
          type="text"
          placeholder={searchPlaceholder || t('admin.people.search_placeholder')}
          value={searchValue}
          onChange={e => onSearchChange(e.target.value)}
          onKeyDown={e => { if (e.key === 'Enter' && onSearchSubmit) onSearchSubmit(); }}
          className="w-full pl-10 pr-4 py-2 bg-zinc-900/80 border border-zinc-800/50 rounded-xl text-sm text-white placeholder:text-zinc-600 focus:border-yellow-500/50 focus:outline-none transition-colors"
        />
      </div>
      {fields.map(field => (
        <select
          key={field.key}
          aria-label={field.label}
          value={field.value}
          onChange={e => field.onChange(e.target.value)}
          className="bg-zinc-900/80 border border-zinc-800/50 rounded-xl px-4 py-2 text-xs text-white focus:border-yellow-500/50 focus:outline-none transition-colors"
        >
          {field.options.map(opt => (
            <option key={opt.value} value={opt.value}>{opt.label}</option>
          ))}
        </select>
      ))}
      {onRefresh && (
        <button
          onClick={onRefresh}
          aria-label={t('admin.people.refresh')}
          className="text-zinc-500 hover:text-white hover:rotate-180 p-1.5 transition-all duration-300"
        >
          <RefreshCw className="w-4 h-4" />
        </button>
      )}
    </motion.div>
  );
}
