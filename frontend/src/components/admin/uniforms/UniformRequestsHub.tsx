import { useEffect, useState } from 'react';
import { useLanguage } from '../../../lib/LanguageContext';
import { api } from '../../../lib/api';
import type { UniformRequestDto, UniformStatus } from '../../../lib/api/uniform';
import { TabBar } from '../../shared/TabBar';
import { UniformRequestTable } from './UniformRequestTable';
import { UniformRequestDrawer } from './UniformRequestDrawer';

type Filter = 'all' | UniformStatus;

const FILTERS: Filter[] = [
  'all',
  'PENDING',
  'QUOTED',
  'PAID',
  'IN_PRODUCTION',
  'SHIPPED',
  'DELIVERED',
];

export default function UniformRequestsHub() {
  const { t } = useLanguage();
  const [filter, setFilter] = useState<Filter>('all');
  const [requests, setRequests] = useState<UniformRequestDto[]>([]);
  const [selected, setSelected] = useState<UniformRequestDto | null>(null);

  useEffect(() => {
    api.uniforms
      .adminList(filter === 'all' ? undefined : filter)
      .then(setRequests)
      .catch(() => setRequests([]));
  }, [filter]);

  return (
    <div className="p-4">
      <h2 className="font-black uppercase italic tracking-tighter text-2xl mb-4">
        {t('uniform.admin.hub.heading')}
      </h2>
      <TabBar
        tabs={FILTERS.map((f) => ({
          key: f,
          label: t(`uniform.admin.filter.${f.toLowerCase()}`),
        }))}
        active={filter}
        onChange={(k) => setFilter(k as Filter)}
      />
      <div className="mt-4">
        <UniformRequestTable requests={requests} onSelect={setSelected} />
        {requests.length === 0 && (
          <p className="text-sm text-zinc-400 p-4">{t('uniform.admin.hub.empty')}</p>
        )}
      </div>
      {selected && (
        <UniformRequestDrawer request={selected} onClose={() => setSelected(null)} />
      )}
    </div>
  );
}
