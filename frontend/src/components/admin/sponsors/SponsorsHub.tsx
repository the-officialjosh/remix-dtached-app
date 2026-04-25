import { useCallback, useEffect, useState } from 'react';
import { Handshake, Pencil, Plus, Trash2, ExternalLink, MapPin, Sliders } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import { LoadingSpinner } from '../../shared/LoadingSpinner';
import { ErrorBanner } from '../../shared/ErrorBanner';
import { TabBar } from '../../shared/TabBar';
import type { TabItem } from '../../shared/TabBar';
import { api } from '../../../lib/api';
import type { Sponsor } from '../../../types/sponsor';
import SponsorFormModal from './SponsorFormModal';
import SponsorPlacementsPanel from './SponsorPlacementsPanel';
import SponsorSlotConfigPanel from './SponsorSlotConfigPanel';

type TabKey = 'sponsors' | 'placements' | 'slot-config';

type ModalState =
  | { mode: 'closed' }
  | { mode: 'create' }
  | { mode: 'edit'; sponsor: Sponsor };

export default function SponsorsHub() {
  const { t } = useLanguage();
  const [activeTab, setActiveTab] = useState<TabKey>('sponsors');
  const [sponsors, setSponsors] = useState<Sponsor[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [modal, setModal] = useState<ModalState>({ mode: 'closed' });
  const [deletingId, setDeletingId] = useState<number | null>(null);
  const [deleteError, setDeleteError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setLoadError(null);
    try {
      const data = await api.admin.getSponsors();
      setSponsors(data);
    } catch (err) {
      const message = err instanceof Error ? err.message : t('admin.sponsors.load_error');
      setLoadError(message);
      setSponsors([]);
    } finally {
      setLoading(false);
    }
  }, [t]);

  useEffect(() => { void load(); }, [load]);

  const openCreate = () => setModal({ mode: 'create' });
  const openEdit = (sponsor: Sponsor) => setModal({ mode: 'edit', sponsor });
  const closeModal = () => setModal({ mode: 'closed' });

  const handleSaved = () => {
    closeModal();
    void load();
  };

  const handleDelete = async (sponsor: Sponsor) => {
    if (!window.confirm(t('admin.sponsors.confirm_delete'))) return;
    setDeletingId(sponsor.id);
    setDeleteError(null);
    try {
      await api.admin.deleteSponsor(sponsor.id);
      setSponsors((prev) => prev.filter((s) => s.id !== sponsor.id));
    } catch (err) {
      const message = err instanceof Error ? err.message : t('admin.sponsors.delete_error');
      setDeleteError(message);
    } finally {
      setDeletingId(null);
    }
  };

  const editingSponsor = modal.mode === 'edit' ? modal.sponsor : null;
  const modalOpen = modal.mode !== 'closed';

  const tabs: TabItem[] = [
    { key: 'sponsors', label: t('admin.sponsors.tab.sponsors'), icon: Handshake },
    { key: 'placements', label: t('admin.sponsors.tab.placements'), icon: MapPin },
    { key: 'slot-config', label: t('admin.sponsors.tab.slot_config'), icon: Sliders },
  ];

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col lg:flex-row lg:items-end lg:justify-between gap-4">
        <div>
          <h1 className="text-2xl lg:text-3xl font-black uppercase italic tracking-tighter text-white">
            {t('admin.sponsors.title')}
          </h1>
          <p className="text-sm text-zinc-500 mt-1">{t('admin.sponsors.subtitle')}</p>
        </div>
        {activeTab === 'sponsors' && (
          <button
            type="button"
            onClick={openCreate}
            className="inline-flex items-center justify-center gap-2 px-4 py-2.5 text-sm font-black uppercase tracking-wider text-black bg-yellow-500 rounded-lg hover:bg-yellow-400 transition-colors"
          >
            <Plus className="w-4 h-4" />
            {t('admin.sponsors.new')}
          </button>
        )}
      </div>

      <TabBar
        tabs={tabs}
        active={activeTab}
        onChange={(k) => setActiveTab(k as TabKey)}
        variant="underline"
        layoutId="sponsors-hub-tab"
      />

      {activeTab === 'sponsors' ? (
        <>
          {loadError && <ErrorBanner message={loadError} />}
          {deleteError && <ErrorBanner message={deleteError} />}

          {loading ? (
            <div className="flex items-center justify-center py-16">
              <LoadingSpinner size="lg" />
              <span className="ml-3 text-sm text-zinc-500">{t('admin.sponsors.loading')}</span>
            </div>
          ) : sponsors.length === 0 && !loadError ? (
            <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-10 text-center">
              <Handshake className="w-10 h-10 text-zinc-700 mx-auto mb-3" />
              <p className="text-sm text-zinc-500">{t('admin.sponsors.empty')}</p>
            </div>
          ) : (
            <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl overflow-hidden">
              <ul className="divide-y divide-zinc-800/50">
                {sponsors.map((sponsor) => (
                  <li key={sponsor.id} className="flex flex-col lg:flex-row lg:items-center gap-3 p-4 lg:p-5">
                    <div className="flex items-center gap-3 flex-1 min-w-0">
                      <div className="w-12 h-12 shrink-0 bg-zinc-800/60 rounded-xl border border-zinc-800/60 overflow-hidden flex items-center justify-center">
                        {sponsor.logoUrl ? (
                          <img
                            src={sponsor.logoUrl}
                            alt={sponsor.name}
                            referrerPolicy="no-referrer"
                            className="w-full h-full object-contain"
                          />
                        ) : (
                          <Handshake className="w-5 h-5 text-zinc-600" />
                        )}
                      </div>
                      <div className="flex-1 min-w-0">
                        <div className="flex items-center gap-2 flex-wrap">
                          <p className="text-sm font-black uppercase tracking-tight text-white truncate">
                            {sponsor.name}
                          </p>
                          <span
                            className={
                              sponsor.isActive
                                ? 'text-[10px] font-bold uppercase tracking-widest text-yellow-500'
                                : 'text-[10px] font-bold uppercase tracking-widest text-zinc-500'
                            }
                          >
                            {sponsor.isActive ? t('admin.sponsors.active') : t('admin.sponsors.inactive')}
                          </span>
                        </div>
                        {sponsor.description && (
                          <p className="text-xs text-zinc-500 mt-0.5 truncate">{sponsor.description}</p>
                        )}
                        {sponsor.websiteUrl && (
                          <a
                            href={sponsor.websiteUrl}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="text-xs text-zinc-400 hover:text-yellow-500 mt-1 inline-flex items-center gap-1"
                          >
                            <ExternalLink className="w-3 h-3" />
                            {t('admin.sponsors.visit_site')}
                          </a>
                        )}
                      </div>
                    </div>
                    <div className="flex items-center gap-2 shrink-0 lg:ml-4">
                      <button
                        type="button"
                        onClick={() => openEdit(sponsor)}
                        className="px-3 py-2 text-xs font-bold text-zinc-300 bg-zinc-800/60 border border-zinc-800 rounded-lg hover:bg-zinc-800 transition-colors inline-flex items-center gap-1.5"
                        aria-label={t('admin.sponsors.actions.edit')}
                      >
                        <Pencil className="w-3.5 h-3.5" />
                        {t('admin.sponsors.actions.edit')}
                      </button>
                      <button
                        type="button"
                        onClick={() => void handleDelete(sponsor)}
                        disabled={deletingId === sponsor.id}
                        className="px-3 py-2 text-xs font-bold text-red-400 bg-red-500/10 border border-red-500/20 rounded-lg hover:bg-red-500/20 transition-colors inline-flex items-center gap-1.5 disabled:opacity-50"
                        aria-label={t('admin.sponsors.actions.delete')}
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                        {t('admin.sponsors.actions.delete')}
                      </button>
                    </div>
                  </li>
                ))}
              </ul>
            </div>
          )}
        </>
      ) : activeTab === 'placements' ? (
        <SponsorPlacementsPanel sponsors={sponsors} />
      ) : (
        <SponsorSlotConfigPanel />
      )}

      <SponsorFormModal
        open={modalOpen}
        sponsor={editingSponsor}
        onClose={closeModal}
        onSaved={handleSaved}
      />
    </div>
  );
}
