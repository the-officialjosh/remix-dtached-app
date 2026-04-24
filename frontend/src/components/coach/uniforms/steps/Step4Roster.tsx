import { Trash2, UserPlus } from 'lucide-react';
import { useLanguage } from '../../../../lib/LanguageContext';
import type { UniformRequestDto, UniformRequestDraftBody } from '../../../../lib/api/uniform';

const SIZES = ['YS', 'YM', 'YL', 'AS', 'AM', 'AL', 'AXL', 'A2XL'];

interface Step4Props {
  draft: UniformRequestDto;
  patch: (delta: UniformRequestDraftBody) => void;
}

type Row = NonNullable<UniformRequestDraftBody['roster']>[number];

export function Step4Roster({ draft, patch }: Step4Props) {
  const { t } = useLanguage();
  const rows: Row[] = draft.roster.map((r) => ({
    playerId: r.playerId,
    playerName: r.playerName,
    jerseyNumber: r.jerseyNumber,
    jerseySize: r.jerseySize ?? 'AM',
    shortsSize: r.shortsSize ?? 'AM',
  }));

  const update = (idx: number, delta: Partial<Row>) => {
    const next = rows.map((r, i) => (i === idx ? { ...r, ...delta } : r));
    patch({ roster: next });
  };
  const remove = (idx: number) => patch({ roster: rows.filter((_, i) => i !== idx) });
  const addGuest = () =>
    patch({
      roster: [
        ...rows,
        { playerName: '', jerseyNumber: null, jerseySize: 'AM', shortsSize: 'AM' },
      ],
    });

  return (
    <div className="space-y-3">
      <div className="flex items-center justify-between">
        <h2 className="font-black uppercase italic tracking-tighter text-2xl">
          {t('uniform.step4.title')}
        </h2>
        <span className="text-sm text-zinc-400">
          {t('uniform.step4.count').replace('{count}', String(rows.length))}
        </span>
      </div>

      <div className="overflow-x-auto">
        <table className="w-full text-sm">
          <thead>
            <tr className="text-left text-zinc-400">
              <th className="p-2">{t('uniform.step4.col.name')}</th>
              <th className="p-2">{t('uniform.step4.col.number')}</th>
              <th className="p-2">{t('uniform.step4.col.jersey_size')}</th>
              <th className="p-2">{t('uniform.step4.col.shorts_size')}</th>
              <th className="p-2"></th>
            </tr>
          </thead>
          <tbody>
            {rows.map((row, idx) => (
              <tr key={idx} className="border-t border-zinc-800/60">
                <td className="p-2">
                  <input
                    value={row.playerName}
                    onChange={(e) => update(idx, { playerName: e.target.value })}
                    className="w-full bg-zinc-900/40 border border-zinc-800 rounded px-2 py-1"
                  />
                </td>
                <td className="p-2">
                  <input
                    type="number"
                    value={row.jerseyNumber ?? ''}
                    onChange={(e) =>
                      update(idx, { jerseyNumber: e.target.value ? Number(e.target.value) : null })
                    }
                    className="w-20 bg-zinc-900/40 border border-zinc-800 rounded px-2 py-1"
                  />
                </td>
                <td className="p-2">
                  <select
                    value={row.jerseySize}
                    onChange={(e) => update(idx, { jerseySize: e.target.value })}
                    className="bg-zinc-900/40 border border-zinc-800 rounded px-2 py-1"
                  >
                    {SIZES.map((s) => (
                      <option key={s}>{s}</option>
                    ))}
                  </select>
                </td>
                <td className="p-2">
                  <select
                    value={row.shortsSize}
                    onChange={(e) => update(idx, { shortsSize: e.target.value })}
                    className="bg-zinc-900/40 border border-zinc-800 rounded px-2 py-1"
                  >
                    {SIZES.map((s) => (
                      <option key={s}>{s}</option>
                    ))}
                  </select>
                </td>
                <td className="p-2">
                  <button
                    type="button"
                    onClick={() => remove(idx)}
                    className="text-zinc-400 hover:text-red-400"
                    aria-label="Remove row"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <button
        type="button"
        onClick={addGuest}
        className="inline-flex items-center gap-2 text-sm text-yellow-400 hover:text-yellow-300"
      >
        <UserPlus className="w-4 h-4" /> {t('uniform.step4.add_guest')}
      </button>

      {rows.length === 0 && <p className="text-sm text-red-400">{t('uniform.step4.empty')}</p>}
    </div>
  );
}
