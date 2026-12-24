import React, { useState, useEffect, useCallback, useRef } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { Mail } from 'lucide-react';
import { api } from '../../../lib/api';
import { useLanguage } from '../../../lib/LanguageContext';
import { BulkActionsGrid, type CustomFormState } from './BulkEmailActions';
import type { EmailPreview, EmailHistoryEntry, BulkEmailResult, ReminderType } from '../../../types/email';
import { useToast } from '../../../hooks/useToast';
import { EmailHistoryTable } from './EmailHistoryTable';

// ─── Types ─────────────────────────────────────────────────────────
type Tab = 'actions' | 'history';

// ─── Main Component ────────────────────────────────────────────────
export default function AdminEmailCenter() {
  const { t } = useLanguage();
  const { showToast, ToastOverlay } = useToast();
  const previewRequest = useRef(0);

  // Tab state
  const [tab, setTab] = useState<Tab>('actions');

  // Bulk action state
  const [previewType, setPreviewType] = useState<ReminderType | null>(null);
  const [previewData, setPreviewData] = useState<EmailPreview | null>(null);
  const [previewLoading, setPreviewLoading] = useState(false);
  const [sending, setSending] = useState(false);
  const [sendResult, setSendResult] = useState<BulkEmailResult | null>(null);

  // Custom email state
  const [customForm, setCustomForm] = useState<CustomFormState>({
    subject: '',
    body: '',
    recipientGroup: 'all-players',
    userIds: [],
  });
  const [customExpanded, setCustomExpanded] = useState(false);
  const [customSending, setCustomSending] = useState(false);
  const [customResult, setCustomResult] = useState<BulkEmailResult | null>(null);
  const [userSearch, setUserSearch] = useState('');
  const [searchResults, setSearchResults] = useState<{ id: number; name: string; email: string }[]>([]);
  const [searchLoading, setSearchLoading] = useState(false);

  // History state
  const [historyData, setHistoryData] = useState<EmailHistoryEntry[]>([]);
  const [historyPage, setHistoryPage] = useState(0);
  const [historyTotal, setHistoryTotal] = useState(0);
  const [historyLoading, setHistoryLoading] = useState(false);

  // ─── Fetch preview data ──────────────────────────────────────────
  const handlePreview = async (type: ReminderType) => {
    const request = ++previewRequest.current;
    // Toggle off if already open
    if (previewType === type) {
      setPreviewType(null);
      setPreviewData(null);
      setSendResult(null);
      return;
    }

    setPreviewType(type);
    setPreviewData(null);
    setSendResult(null);
    setPreviewLoading(true);

    try {
      const data = await api.admin.emailPreview(type);
      if (request === previewRequest.current) setPreviewData(data);
    } catch {
      if (request !== previewRequest.current) return;
      setPreviewType(null);
      showToast(t('admin.email.preview_error'), 'error');
    } finally {
      if (request === previewRequest.current) setPreviewLoading(false);
    }
  };

  // ─── Send bulk email ─────────────────────────────────────────────
  const handleSendBulk = async (type: ReminderType) => {
    setSending(true);
    try {
      const result = await api.admin.sendBulkEmail({ type });
      setSendResult(result);
    } catch {
      showToast(t('admin.email.send_error'), 'error');
    }
    setSending(false);
  };

  // ─── Send custom email ───────────────────────────────────────────
  const handleSendCustom = async () => {
    if (!customForm.subject.trim() || !customForm.body.trim()) return;
    if (customForm.recipientGroup === 'specific' && !customForm.userIds.length) return;
    setCustomSending(true);
    try {
      const result = await api.admin.sendCustomEmail({
        subject: customForm.subject,
        body: customForm.body,
        recipientGroup: customForm.recipientGroup,
        userIds: customForm.recipientGroup === 'specific' ? customForm.userIds : undefined,
      });
      setCustomResult(result);
      setCustomForm({ subject: '', body: '', recipientGroup: 'all-players', userIds: [] });
    } catch {
      showToast(t('admin.email.send_error'), 'error');
    }
    setCustomSending(false);
  };

  // ─── Search users ────────────────────────────────────────────────
  useEffect(() => {
    if (userSearch.length < 2 || customForm.recipientGroup !== 'specific') {
      setSearchResults([]);
      setSearchLoading(false);
      return;
    }
    let cancelled = false;
    const timer = setTimeout(async () => {
      setSearchLoading(true);
      try {
        const users = await api.admin.getUsers({ search: userSearch });
        if (cancelled) return;
        setSearchResults(
          (users || []).slice(0, 20).map((u: { id: number; firstName?: string; lastName?: string; email: string }) => ({
            id: u.id,
            name: `${u.firstName || ''} ${u.lastName || ''}`.trim() || u.email,
            email: u.email,
          }))
        );
      } catch {
        if (!cancelled) setSearchResults([]);
      } finally {
        if (!cancelled) setSearchLoading(false);
      }
    }, 300);
    return () => { cancelled = true; clearTimeout(timer); };
  }, [userSearch, customForm.recipientGroup]);

  // ─── Fetch email history ─────────────────────────────────────────
  const loadHistory = useCallback(async () => {
    setHistoryLoading(true);
    try {
      const data = await api.admin.emailHistory({ page: historyPage, size: 10 });
      setHistoryData(data.content || []);
      setHistoryTotal(data.totalPages || 0);
    } catch (err) {
      console.warn('Failed to load email history:', (err as Error).message);
      setHistoryData([]);
    }
    setHistoryLoading(false);
  }, [historyPage]);

  useEffect(() => {
    if (tab === 'history') loadHistory();
  }, [tab, loadHistory]);

  // ─── Tabs ────────────────────────────────────────────────────────
  const tabs: { key: Tab; label: string }[] = [
    { key: 'actions', label: t('admin.email.bulk_actions') },
    { key: 'history', label: t('admin.email.history') },
  ];

  return (
    <div className="space-y-8">
      {ToastOverlay}
      {/* ── Page Header ── */}
      <div className="flex items-center gap-4">
        <div className="p-2.5 bg-yellow-500/10 border border-yellow-500/20 rounded-xl">
          <Mail className="w-5 h-5 text-yellow-500" />
        </div>
        <div>
          <h2 className="text-lg font-black text-white uppercase italic tracking-tighter">
            {t('admin.email.title')}
          </h2>
          <p className="text-xs text-zinc-500 mt-0.5">{t('admin.email.subtitle')}</p>
        </div>
      </div>

      {/* ── Tab Bar ── */}
      <div className="flex items-center border-b border-zinc-800/60">
        {tabs.map((item) => {
          const isActive = tab === item.key;
          return (
            <button
              key={item.key}
              onClick={() => setTab(item.key)}
              className={`relative px-4 py-2.5 text-sm font-medium transition-colors ${
                isActive ? 'text-white' : 'text-zinc-500 hover:text-zinc-300'
              }`}
            >
              {item.label}
              {isActive && (
                <motion.div
                  layoutId="email-tab-underline"
                  className="absolute bottom-0 left-0 right-0 h-0.5 bg-yellow-500 rounded-full"
                  transition={{ type: 'spring', stiffness: 400, damping: 30 }}
                />
              )}
            </button>
          );
        })}
      </div>

      {/* ── Content ── */}
      <AnimatePresence mode="wait">
        {tab === 'actions' ? (
          <motion.div
            key="actions"
            initial={{ opacity: 0, y: 8 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -8 }}
            transition={{ duration: 0.2 }}
          >
            <BulkActionsGrid
              t={t}
              previewType={previewType}
              previewData={previewData}
              previewLoading={previewLoading}
              sending={sending}
              sendResult={sendResult}
              onPreview={handlePreview}
              onSend={handleSendBulk}
              customExpanded={customExpanded}
              setCustomExpanded={setCustomExpanded}
              customForm={customForm}
              setCustomForm={update => {
                setCustomResult(null);
                setCustomForm(update);
              }}
              customSending={customSending}
              customResult={customResult}
              onSendCustom={handleSendCustom}
              userSearch={userSearch}
              setUserSearch={setUserSearch}
              searchResults={searchResults}
              searchLoading={searchLoading}
            />
          </motion.div>
        ) : (
          <motion.div
            key="history"
            initial={{ opacity: 0, y: 8 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -8 }}
            transition={{ duration: 0.2 }}
          >
            <EmailHistoryTable
              t={t}
              data={historyData}
              loading={historyLoading}
              page={historyPage}
              totalPages={historyTotal}
              onPageChange={setHistoryPage}
            />
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}
