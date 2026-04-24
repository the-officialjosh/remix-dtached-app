import { useEffect, useState } from 'react';
import { Save, Send, Eye, RotateCcw } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import { adminRecapsApi, type EventRecap } from '../../../lib/api/recap';

interface RecapEditorProps {
  eventId: number;
  onSaved?: (recap: EventRecap) => void;
}

type Mode = 'edit' | 'preview';

export function RecapEditor({ eventId, onSaved }: RecapEditorProps) {
  const { t } = useLanguage();
  const [recap, setRecap] = useState<EventRecap | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [mode, setMode] = useState<Mode>('edit');

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    adminRecapsApi.get(eventId)
      .then((data) => { if (!cancelled) setRecap(data); })
      .catch(() => { if (!cancelled) setRecap(null); })
      .finally(() => { if (!cancelled) setLoading(false); });
    return () => { cancelled = true; };
  }, [eventId]);

  const handleGenerate = async () => {
    setSaving(true);
    setError(null);
    try {
      const created = await adminRecapsApi.generate(eventId);
      setRecap(created);
      onSaved?.(created);
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e));
    } finally {
      setSaving(false);
    }
  };

  const handleSave = async () => {
    if (!recap) return;
    setSaving(true);
    setError(null);
    try {
      const updated = await adminRecapsApi.update(recap.id, {
        title: recap.title,
        bodyMarkdown: recap.bodyMarkdown,
      });
      setRecap(updated);
      onSaved?.(updated);
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e));
    } finally {
      setSaving(false);
    }
  };

  const handlePublishToggle = async () => {
    if (!recap) return;
    setSaving(true);
    setError(null);
    try {
      const updated = recap.status === 'PUBLISHED'
        ? await adminRecapsApi.unpublish(recap.id)
        : await adminRecapsApi.publish(recap.id);
      setRecap(updated);
      onSaved?.(updated);
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e));
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return <div className="text-zinc-400">{t('common.loading')}</div>;
  }

  if (!recap) {
    return (
      <div className="rounded-lg border border-zinc-800/50 bg-zinc-900/40 p-4 backdrop-blur-sm">
        <p className="mb-3 text-sm text-zinc-300">{t('admin.recap.no_draft')}</p>
        <button
          type="button"
          onClick={handleGenerate}
          disabled={saving}
          className="rounded-md bg-yellow-500 px-3 py-2 text-sm font-bold text-black hover:bg-yellow-400 disabled:opacity-50"
        >
          {saving ? t('common.loading') : t('admin.recap.generate_draft')}
        </button>
        {error && <p className="mt-2 text-sm text-red-400">{error}</p>}
      </div>
    );
  }

  return (
    <div className="rounded-lg border border-zinc-800/50 bg-zinc-900/40 p-4 backdrop-blur-sm">
      <div className="mb-3 flex items-center justify-between gap-3">
        <input
          type="text"
          value={recap.title}
          onChange={(e) => setRecap({ ...recap, title: e.target.value })}
          className="flex-1 rounded-md border border-zinc-800/50 bg-zinc-950/60 px-3 py-2 text-sm text-zinc-100"
          maxLength={200}
          aria-label={t('admin.recap.title_label')}
        />
        <span className="whitespace-nowrap rounded-md border border-zinc-700 px-2 py-1 text-xs uppercase tracking-tight text-zinc-300">
          {recap.status}
        </span>
      </div>

      <div className="mb-2 flex items-center gap-2 text-xs">
        <button
          type="button"
          onClick={() => setMode('edit')}
          className={`rounded-md border px-2 py-1 ${mode === 'edit' ? 'border-yellow-500 text-yellow-500' : 'border-zinc-700 text-zinc-400'}`}
        >
          {t('admin.recap.edit')}
        </button>
        <button
          type="button"
          onClick={() => setMode('preview')}
          className={`rounded-md border px-2 py-1 ${mode === 'preview' ? 'border-yellow-500 text-yellow-500' : 'border-zinc-700 text-zinc-400'}`}
        >
          <Eye className="mr-1 inline h-3 w-3" />
          {t('admin.recap.preview')}
        </button>
      </div>

      {mode === 'edit' ? (
        <textarea
          value={recap.bodyMarkdown}
          onChange={(e) => setRecap({ ...recap, bodyMarkdown: e.target.value })}
          className="min-h-[300px] w-full rounded-md border border-zinc-800/50 bg-zinc-950/60 px-3 py-2 font-mono text-sm text-zinc-100"
          aria-label={t('admin.recap.body_label')}
        />
      ) : (
        <pre className="min-h-[300px] whitespace-pre-wrap rounded-md border border-zinc-800/50 bg-zinc-950/60 px-3 py-2 text-sm text-zinc-100">
          {recap.bodyMarkdown}
        </pre>
      )}

      <div className="mt-3 flex items-center gap-2">
        <button
          type="button"
          onClick={handleSave}
          disabled={saving}
          className="inline-flex items-center gap-2 rounded-md bg-zinc-800 px-3 py-2 text-sm font-bold text-zinc-100 hover:bg-zinc-700 disabled:opacity-50"
        >
          <Save className="h-4 w-4" /> {t('admin.recap.save')}
        </button>
        <button
          type="button"
          onClick={handlePublishToggle}
          disabled={saving}
          className="inline-flex items-center gap-2 rounded-md bg-yellow-500 px-3 py-2 text-sm font-bold text-black hover:bg-yellow-400 disabled:opacity-50"
        >
          {recap.status === 'PUBLISHED' ? (
            <>
              <RotateCcw className="h-4 w-4" /> {t('admin.recap.unpublish')}
            </>
          ) : (
            <>
              <Send className="h-4 w-4" /> {t('admin.recap.publish')}
            </>
          )}
        </button>
      </div>
      {error && <p className="mt-2 text-sm text-red-400">{error}</p>}
    </div>
  );
}
