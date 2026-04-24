import { useState } from 'react';
import { X } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import type { UniformRequestDto } from '../../../lib/api/uniform';
import { QuoteTab } from './QuoteTab';

type DrawerTab = 'overview' | 'roster' | 'files' | 'quote' | 'status';

interface Props {
  request: UniformRequestDto;
  onClose: () => void;
  onRequestUpdated?: (updated: UniformRequestDto) => void;
}

const TABS: DrawerTab[] = ['overview', 'roster', 'files', 'quote', 'status'];

export function UniformRequestDrawer({ request: initialRequest, onClose, onRequestUpdated }: Props) {
  const { t } = useLanguage();
  const [tab, setTab] = useState<DrawerTab>('overview');
  const [request, setRequest] = useState<UniformRequestDto>(initialRequest);

  function handleQuoted(updated: UniformRequestDto) {
    setRequest(updated);
    onRequestUpdated?.(updated);
  }

  return (
    <div className="fixed inset-0 z-40 flex justify-end">
      <div className="absolute inset-0 bg-black/60" onClick={onClose} />
      <aside className="relative w-full max-w-xl bg-zinc-950 border-l border-zinc-800 overflow-y-auto">
        <header className="p-4 flex items-center justify-between border-b border-zinc-800">
          <h3 className="font-black uppercase italic tracking-tighter">
            {t('uniform.admin.drawer.title').replace('{id}', String(request.id))}
          </h3>
          <button type="button" onClick={onClose} aria-label={t('uniform.admin.drawer.close')}>
            <X className="w-5 h-5" />
          </button>
        </header>
        <nav className="flex border-b border-zinc-800">
          {TABS.map((k) => (
            <button
              key={k}
              type="button"
              onClick={() => setTab(k)}
              className={`flex-1 py-3 text-sm ${tab === k ? 'text-yellow-500 border-b-2 border-yellow-500' : 'text-zinc-400'}`}
            >
              {t(`uniform.admin.drawer.tab.${k}`)}
            </button>
          ))}
        </nav>
        <div className="p-4">
          {tab === 'overview' && (
            <dl className="space-y-2 text-sm">
              <div>
                <dt className="text-zinc-400">{t('uniform.admin.drawer.overview.status')}</dt>
                <dd>{request.status}</dd>
              </div>
              <div>
                <dt className="text-zinc-400">{t('uniform.admin.drawer.overview.submitted')}</dt>
                <dd>{request.submittedAt ?? '\u2013'}</dd>
              </div>
              <div>
                <dt className="text-zinc-400">{t('uniform.admin.drawer.overview.design_path')}</dt>
                <dd>{request.designPath ?? '\u2013'}</dd>
              </div>
              <div>
                <dt className="text-zinc-400">{t('uniform.admin.drawer.overview.primary')}</dt>
                <dd>{request.primaryColor ?? '\u2013'}</dd>
              </div>
              <div>
                <dt className="text-zinc-400">{t('uniform.admin.drawer.overview.secondary')}</dt>
                <dd>{request.secondaryColor ?? '\u2013'}</dd>
              </div>
              <div>
                <dt className="text-zinc-400">{t('uniform.admin.drawer.overview.font')}</dt>
                <dd>{request.fontChoice ?? '\u2013'}</dd>
              </div>
              <div>
                <dt className="text-zinc-400">{t('uniform.admin.drawer.overview.names_on_back')}</dt>
                <dd>{String(!!request.namesOnBack)}</dd>
              </div>
            </dl>
          )}
          {tab === 'roster' && (
            <table className="w-full text-sm">
              <thead>
                <tr className="text-left text-zinc-400">
                  <th className="p-2">{t('uniform.step4.col.name')}</th>
                  <th className="p-2">{t('uniform.step4.col.number')}</th>
                  <th className="p-2">{t('uniform.step4.col.jersey_size')}</th>
                  <th className="p-2">{t('uniform.step4.col.shorts_size')}</th>
                </tr>
              </thead>
              <tbody>
                {request.roster.map((r) => (
                  <tr key={r.id} className="border-t border-zinc-800/60">
                    <td className="p-2">{r.playerName}</td>
                    <td className="p-2">{r.jerseyNumber ?? '\u2013'}</td>
                    <td className="p-2">{r.jerseySize ?? '\u2013'}</td>
                    <td className="p-2">{r.shortsSize ?? '\u2013'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
          {tab === 'files' && (
            <ul className="space-y-2">
              {request.files.map((f) => (
                <li key={f.id}>
                  <a
                    href={f.downloadUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="underline text-yellow-400"
                  >
                    {f.originalFilename}
                  </a>{' '}
                  <span className="text-xs text-zinc-400">({f.kind})</span>
                </li>
              ))}
              {request.files.length === 0 && (
                <p className="text-sm text-zinc-400">{t('uniform.admin.drawer.files.empty')}</p>
              )}
            </ul>
          )}
          {tab === 'quote' && (
            <QuoteTab request={request} onQuoted={handleQuoted} />
          )}
          {tab === 'status' && (
            <p className="text-sm text-zinc-400">{t('uniform.admin.drawer.status.placeholder')}</p>
          )}
        </div>
      </aside>
    </div>
  );
}
