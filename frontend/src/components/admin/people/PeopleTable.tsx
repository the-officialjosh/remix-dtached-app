import React from 'react';
import { motion } from 'motion/react';
import { useLanguage } from '../../../lib/LanguageContext';

export interface PeopleColumn<Row> {
  key: string;
  header: string;
  align?: 'left' | 'right' | 'center';
  render: (row: Row) => React.ReactNode;
  widthClass?: string;
}

interface PeopleTableProps<Row> {
  rows: Row[];
  columns: PeopleColumn<Row>[];
  getRowKey: (row: Row) => string | number;
  onRowClick?: (row: Row) => void;
  rowAccentClass?: (row: Row) => string | undefined;
  loading?: boolean;
  emptyLabel?: string;
  countLabel?: string;
}

export function PeopleTable<Row>({
  rows,
  columns,
  getRowKey,
  onRowClick,
  rowAccentClass,
  loading = false,
  emptyLabel,
  countLabel,
}: PeopleTableProps<Row>) {
  const { t } = useLanguage();

  if (loading) {
    return (
      <div className="flex justify-center py-12" role="status" aria-label={t('admin.people.loading')}>
        <div className="w-6 h-6 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
      </div>
    );
  }

  if (rows.length === 0) {
    return (
      <motion.div
        initial={{ opacity: 0, scale: 0.95 }}
        animate={{ opacity: 1, scale: 1 }}
        className="p-12 text-center bg-zinc-900/40 backdrop-blur-sm rounded-2xl border border-zinc-800/50 border-dashed"
      >
        <p className="text-zinc-500 font-medium italic">{emptyLabel || t('admin.people.empty')}</p>
      </motion.div>
    );
  }

  const alignClass = (a?: 'left' | 'right' | 'center') =>
    a === 'right' ? 'text-right' : a === 'center' ? 'text-center' : 'text-left';

  return (
    <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl overflow-hidden">
      {countLabel && (
        <div className="px-5 py-2 text-[10px] text-zinc-500 uppercase font-bold tracking-widest border-b border-zinc-800/40">
          {countLabel}
        </div>
      )}
      <div className="overflow-x-auto">
        <table className="w-full">
          <thead>
            <tr className="border-b border-zinc-800/60">
              {columns.map(col => (
                <th
                  key={col.key}
                  className={`${alignClass(col.align)} py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-widest ${col.widthClass || ''}`}
                >
                  {col.header}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {rows.map((row, idx) => {
              const accent = rowAccentClass?.(row) || '';
              return (
                <motion.tr
                  key={getRowKey(row)}
                  initial={{ opacity: 0, x: -10 }}
                  animate={{ opacity: 1, x: 0 }}
                  transition={{ delay: Math.min(idx * 0.02, 0.2), duration: 0.2 }}
                  onClick={onRowClick ? () => onRowClick(row) : undefined}
                  className={`border-b border-zinc-800/30 hover:bg-zinc-800/20 transition-colors border-l-2 ${accent} ${onRowClick ? 'cursor-pointer' : ''}`}
                >
                  {columns.map(col => (
                    <td key={col.key} className={`py-3 px-4 ${alignClass(col.align)}`}>
                      {col.render(row)}
                    </td>
                  ))}
                </motion.tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </div>
  );
}
