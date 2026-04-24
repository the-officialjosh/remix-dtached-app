import { useLanguage } from '../../../lib/LanguageContext';
import type { UniformRequestDto } from '../../../lib/api/uniform';

interface Props {
  requests: UniformRequestDto[];
  onSelect: (r: UniformRequestDto) => void;
}

export function UniformRequestTable({ requests, onSelect }: Props) {
  const { t } = useLanguage();
  return (
    <table className="w-full text-sm">
      <thead>
        <tr className="text-left text-zinc-400">
          <th className="p-2">{t('uniform.admin.col.team')}</th>
          <th className="p-2">{t('uniform.admin.col.submitted')}</th>
          <th className="p-2">{t('uniform.admin.col.status')}</th>
          <th className="p-2">{t('uniform.admin.col.quote')}</th>
          <th className="p-2">{t('uniform.admin.col.needed_by')}</th>
        </tr>
      </thead>
      <tbody>
        {requests.map((r) => (
          <tr
            key={r.id}
            className="border-t border-zinc-800/60 hover:bg-zinc-900/40 cursor-pointer"
            onClick={() => onSelect(r)}
          >
            <td className="p-2">{r.teamName}</td>
            <td className="p-2">{r.submittedAt?.slice(0, 10) ?? '\u2013'}</td>
            <td className="p-2">{r.status}</td>
            <td className="p-2">
              {r.quoteAmountCents !== null ? `$${(r.quoteAmountCents / 100).toFixed(2)}` : '\u2013'}
            </td>
            <td className="p-2">{r.firstEventDate ?? '\u2013'}</td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}
