import React, { useState, useEffect, useCallback } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import {
  Mail, UserX, Users, AlertTriangle, Paintbrush, CalendarClock, CreditCard,
  Eye, Send, CheckCircle, XCircle, ChevronLeft, ChevronRight, Search,
  Loader2, Inbox,
} from 'lucide-react';
import { api } from '../../lib/apiService';
import { useLanguage } from '../../lib/LanguageContext';
import { timeAgo } from '../../lib/timeAgo';

// ─── Types ─────────────────────────────────────────────────────────
type Tab = 'actions' | 'history';

interface PreviewData {
  recipientCount: number;
  recipients: { id: number; name: string; email: string }[];
}

interface SendResult {
  sent: number;
  failed: number;
}

interface HistoryRecord {
  id: number;
  emailType: string;
  recipientEmail: string;
  recipientName: string;
  subject: string;
  status: string;
  createdAt: string;
}

interface HistoryResponse {
  content: HistoryRecord[];
  totalPages: number;
  totalElements: number;
}

// ─── Animation Variants ────────────────────────────────────────────
const containerVariants = {
  hidden: {},
  show: { transition: { staggerChildren: 0.06 } },
};

const cardVariants = {
  hidden: { opacity: 0, y: 18 },
  show: { opacity: 1, y: 0, transition: { duration: 0.4, ease: [0.25, 0.46, 0.45, 0.94] } },
};

const rowVariants = {
  hidden: { opacity: 0, x: -8 },
  show: { opacity: 1, x: 0, transition: { duration: 0.3 } },
};

// ─── Action Card Definitions ───────────────────────────────────────
const EMAIL_ACTIONS = [
  {
    type: 'incomplete-profiles',
    titleKey: 'admin.email.incomplete_profiles',
    descKey: 'admin.email.incomplete_profiles_desc',
    icon: UserX,
    color: 'blue',
    gradient: 'from-blue-500/10 to-blue-600/5',
    border: 'border-blue-500/20',
    iconBg: 'bg-blue-500/10',
    iconColor: 'text-blue-400',
  },
  {
    type: 'coaches-no-players',
    titleKey: 'admin.email.coaches_no_players',
    descKey: 'admin.email.coaches_no_players_desc',
    icon: Users,
    color: 'emerald',
    gradient: 'from-emerald-500/10 to-emerald-600/5',
    border: 'border-emerald-500/20',
    iconBg: 'bg-emerald-500/10',
    iconColor: 'text-emerald-400',
  },
  {
    type: 'free-agent-reminder',
    titleKey: 'admin.email.free_agent_reminder',
    descKey: 'admin.email.free_agent_reminder_desc',
    icon: AlertTriangle,
    color: 'orange',
    gradient: 'from-orange-500/10 to-orange-600/5',
    border: 'border-orange-500/20',
    iconBg: 'bg-orange-500/10',
    iconColor: 'text-orange-400',
  },
  {
    type: 'custom',
    titleKey: 'admin.email.custom',
    descKey: 'admin.email.custom_desc',
    icon: Paintbrush,
    color: 'yellow',
    gradient: 'from-yellow-500/10 to-yellow-600/5',
    border: 'border-yellow-500/20',
    iconBg: 'bg-yellow-500/10',
    iconColor: 'text-yellow-500',
  },
  {
    type: 'event-deadline',
    titleKey: 'admin.email.event_deadline',
    descKey: 'admin.email.event_deadline_desc',
    icon: CalendarClock,
    color: 'red',
    gradient: 'from-red-500/10 to-red-600/5',
    border: 'border-red-500/20',
    iconBg: 'bg-red-500/10',
    iconColor: 'text-red-400',
  },
  {
    type: 'payment-reminder',
    titleKey: 'admin.email.payment_reminder',
    descKey: 'admin.email.payment_reminder_desc',
    icon: CreditCard,
    color: 'amber',
    gradient: 'from-amber-500/10 to-amber-600/5',
    border: 'border-amber-500/20',
    iconBg: 'bg-amber-500/10',
    iconColor: 'text-amber-400',
  },
] as const;

// ─── Email type badge colors ───────────────────────────────────────
const TYPE_COLORS: Record<string, string> = {
  'incomplete-profiles': 'text-blue-400 bg-blue-500/10 border-blue-500/20',
  'coaches-no-players': 'text-emerald-400 bg-emerald-500/10 border-emerald-500/20',
  'free-agent-reminder': 'text-orange-400 bg-orange-500/10 border-orange-500/20',
  'custom': 'text-yellow-500 bg-yellow-500/10 border-yellow-500/20',
  'event-deadline': 'text-red-400 bg-red-500/10 border-red-500/20',
  'payment-reminder': 'text-amber-400 bg-amber-500/10 border-amber-500/20',
};

// ─── Main Component ────────────────────────────────────────────────
export default function AdminEmailCenter() {
  const { t } = useLanguage();

  // Tab state
  const [tab, setTab] = useState<Tab>('actions');

  // Bulk action state
  const [previewType, setPreviewType] = useState<string | null>(null);
  const [previewData, setPreviewData] = useState<PreviewData | null>(null);
  const [previewLoading, setPreviewLoading] = useState(false);
  const [sending, setSending] = useState(false);
  const [sendResult, setSendResult] = useState<SendResult | null>(null);

  // Custom email state
  const [customForm, setCustomForm] = useState({
    subject: '',
    body: '',
    recipientGroup: 'all-players',
    userIds: [] as number[],
  });
  const [customExpanded, setCustomExpanded] = useState(false);
  const [customSending, setCustomSending] = useState(false);
  const [customResult, setCustomResult] = useState<SendResult | null>(null);
  const [userSearch, setUserSearch] = useState('');
  const [searchResults, setSearchResults] = useState<{ id: number; name: string; email: string }[]>([]);
  const [searchLoading, setSearchLoading] = useState(false);

  // History state
  const [historyData, setHistoryData] = useState<HistoryRecord[]>([]);
  const [historyPage, setHistoryPage] = useState(0);
  const [historyTotal, setHistoryTotal] = useState(0);
  const [historyLoading, setHistoryLoading] = useState(false);

  // ─── Fetch preview data ──────────────────────────────────────────
  const handlePreview = async (type: string) => {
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
      setPreviewData(data);
    } catch (err) {
      console.warn('Failed to load preview:', (err as Error).message);
      setPreviewData({ recipientCount: 0, recipients: [] });
    }
    setPreviewLoading(false);
  };

  // ─── Send bulk email ─────────────────────────────────────────────
  const handleSendBulk = async (type: string) => {
    setSending(true);
    try {
      const result = await api.admin.sendBulkEmail({ type });
      setSendResult(result);
    } catch (err) {
      console.warn('Failed to send bulk email:', (err as Error).message);
      setSendResult({ sent: 0, failed: 1 });
    }
    setSending(false);
  };

  // ─── Send custom email ───────────────────────────────────────────
  const handleSendCustom = async () => {
    if (!customForm.subject.trim() || !customForm.body.trim()) return;
    setCustomSending(true);
    try {
      const result = await api.admin.sendCustomEmail({
        subject: customForm.subject,
        body: customForm.body,
        recipientGroup: customForm.recipientGroup,
        userIds: customForm.recipientGroup === 'specific-users' ? customForm.userIds : undefined,
      });
      setCustomResult(result);
      setCustomForm({ subject: '', body: '', recipientGroup: 'all-players', userIds: [] });
    } catch (err) {
      console.warn('Failed to send custom email:', (err as Error).message);
      setCustomResult({ sent: 0, failed: 1 });
    }
    setCustomSending(false);
  };

  // ─── Search users ────────────────────────────────────────────────
  useEffect(() => {
    if (userSearch.length < 2 || customForm.recipientGroup !== 'specific-users') {
      setSearchResults([]);
      return;
    }
    const timer = setTimeout(async () => {
      setSearchLoading(true);
      try {
        const users = await api.admin.getUsers({ search: userSearch });
        setSearchResults(
          (users || []).slice(0, 20).map((u: { id: number; firstName?: string; lastName?: string; email: string }) => ({
            id: u.id,
            name: `${u.firstName || ''} ${u.lastName || ''}`.trim() || u.email,
            email: u.email,
          }))
        );
      } catch {
        setSearchResults([]);
      }
      setSearchLoading(false);
    }, 300);
    return () => clearTimeout(timer);
  }, [userSearch, customForm.recipientGroup]);

  // ─── Fetch email history ─────────────────────────────────────────
  const loadHistory = useCallback(async () => {
    setHistoryLoading(true);
    try {
      const data: HistoryResponse = await api.admin.emailHistory({ page: historyPage, size: 10 });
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
                  className="absolute bottom-0 left-0 right-0 h-[2px] bg-yellow-500 rounded-full"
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
              setCustomForm={setCustomForm}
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

// ─── Bulk Actions Grid ─────────────────────────────────────────────
interface BulkActionsGridProps {
  t: (key: string) => string;
  previewType: string | null;
  previewData: PreviewData | null;
  previewLoading: boolean;
  sending: boolean;
  sendResult: SendResult | null;
  onPreview: (type: string) => void;
  onSend: (type: string) => void;
  customExpanded: boolean;
  setCustomExpanded: (v: boolean) => void;
  customForm: { subject: string; body: string; recipientGroup: string; userIds: number[] };
  setCustomForm: React.Dispatch<React.SetStateAction<{ subject: string; body: string; recipientGroup: string; userIds: number[] }>>;
  customSending: boolean;
  customResult: SendResult | null;
  onSendCustom: () => void;
  userSearch: string;
  setUserSearch: (v: string) => void;
  searchResults: { id: number; name: string; email: string }[];
  searchLoading: boolean;
}

function BulkActionsGrid({
  t,
  previewType,
  previewData,
  previewLoading,
  sending,
  sendResult,
  onPreview,
  onSend,
  customExpanded,
  setCustomExpanded,
  customForm,
  setCustomForm,
  customSending,
  customResult,
  onSendCustom,
  userSearch,
  setUserSearch,
  searchResults,
  searchLoading,
}: BulkActionsGridProps) {
  return (
    <motion.div
      className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4"
      variants={containerVariants}
      initial="hidden"
      animate="show"
    >
      {EMAIL_ACTIONS.map((action) => {
        const Icon = action.icon;
        const isCustom = action.type === 'custom';
        const isOpen = isCustom ? customExpanded : previewType === action.type;

        return (
          <motion.div
            key={action.type}
            variants={cardVariants}
            className={`bg-gradient-to-br ${action.gradient} border ${action.border} rounded-2xl backdrop-blur-sm overflow-hidden transition-all duration-300 ${
              isCustom && customExpanded ? 'sm:col-span-2 lg:col-span-3' : ''
            }`}
          >
            {/* Card Header */}
            <div className="p-5">
              <div className="flex items-start justify-between gap-3 mb-3">
                <div className={`p-2 ${action.iconBg} rounded-xl`}>
                  <Icon className={`w-5 h-5 ${action.iconColor}`} />
                </div>
              </div>
              <h3 className="text-sm font-bold text-white mb-1">
                {t(action.titleKey)}
              </h3>
              <p className="text-xs text-zinc-500 leading-relaxed mb-4">
                {t(action.descKey)}
              </p>

              {/* Preview / Expand Button */}
              {isCustom ? (
                <button
                  onClick={() => setCustomExpanded(!customExpanded)}
                  className="flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold text-yellow-500 bg-yellow-500/10 hover:bg-yellow-500/20 border border-yellow-500/20 rounded-xl transition-all duration-200"
                >
                  <Paintbrush className="w-3.5 h-3.5" />
                  {customExpanded ? 'Collapse' : t('admin.email.custom')}
                </button>
              ) : (
                <button
                  onClick={() => onPreview(action.type)}
                  className="flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold text-zinc-400 bg-zinc-900/60 hover:text-white hover:bg-zinc-800/80 border border-zinc-800/50 rounded-xl transition-all duration-200"
                >
                  <Eye className="w-3.5 h-3.5" />
                  {t('admin.email.preview')}
                </button>
              )}
            </div>

            {/* ── Preview Panel (non-custom cards) ── */}
            {!isCustom && (
              <AnimatePresence>
                {isOpen && (
                  <motion.div
                    initial={{ height: 0, opacity: 0 }}
                    animate={{ height: 'auto', opacity: 1 }}
                    exit={{ height: 0, opacity: 0 }}
                    transition={{ duration: 0.3, ease: [0.25, 0.1, 0.25, 1] }}
                    className="overflow-hidden"
                  >
                    <div className="px-5 pb-5 border-t border-zinc-800/30 pt-4">
                      {previewLoading ? (
                        <div className="flex items-center justify-center py-6">
                          <Loader2 className="w-5 h-5 text-zinc-500 animate-spin" />
                        </div>
                      ) : sendResult ? (
                        <div className="flex items-center gap-3 py-2">
                          <CheckCircle className="w-5 h-5 text-emerald-400 flex-shrink-0" />
                          <span className="text-sm text-zinc-300">
                            <span className="font-bold text-emerald-400">{sendResult.sent}</span>{' '}
                            {t('admin.email.sent')}
                            {sendResult.failed > 0 && (
                              <>
                                {', '}
                                <span className="font-bold text-red-400">{sendResult.failed}</span>{' '}
                                {t('admin.email.failed')}
                              </>
                            )}
                          </span>
                        </div>
                      ) : previewData ? (
                        <>
                          <p className="text-xs text-zinc-400 mb-3">
                            <span className="font-bold text-white">{previewData.recipientCount}</span>{' '}
                            {t('admin.email.recipients')}
                          </p>
                          {previewData.recipients.length > 0 && (
                            <div className="space-y-1.5 mb-4">
                              {previewData.recipients.slice(0, 10).map((r) => (
                                <div key={r.id} className="flex items-center gap-2 text-xs">
                                  <span className="w-1 h-1 rounded-full bg-zinc-600 flex-shrink-0" />
                                  <span className="text-zinc-300 truncate">{r.name}</span>
                                  <span className="text-zinc-600 truncate hidden sm:inline">{r.email}</span>
                                </div>
                              ))}
                            </div>
                          )}
                          {previewData.recipientCount > 0 && (
                            <button
                              onClick={() => onSend(action.type)}
                              disabled={sending}
                              className="flex items-center gap-2 px-4 py-2.5 bg-yellow-500 text-black text-xs font-bold rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50 disabled:hover:bg-yellow-500 shadow-lg shadow-yellow-500/20"
                            >
                              {sending ? (
                                <Loader2 className="w-3.5 h-3.5 animate-spin" />
                              ) : (
                                <Send className="w-3.5 h-3.5" />
                              )}
                              {sending ? t('admin.email.sending') : t('admin.email.send')}
                            </button>
                          )}
                        </>
                      ) : null}
                    </div>
                  </motion.div>
                )}
              </AnimatePresence>
            )}

            {/* ── Custom Email Form ── */}
            {isCustom && (
              <AnimatePresence>
                {customExpanded && (
                  <motion.div
                    initial={{ height: 0, opacity: 0 }}
                    animate={{ height: 'auto', opacity: 1 }}
                    exit={{ height: 0, opacity: 0 }}
                    transition={{ duration: 0.3, ease: [0.25, 0.1, 0.25, 1] }}
                    className="overflow-hidden"
                  >
                    <CustomEmailForm
                      t={t}
                      form={customForm}
                      setForm={setCustomForm}
                      sending={customSending}
                      result={customResult}
                      onSend={onSendCustom}
                      userSearch={userSearch}
                      setUserSearch={setUserSearch}
                      searchResults={searchResults}
                      searchLoading={searchLoading}
                    />
                  </motion.div>
                )}
              </AnimatePresence>
            )}
          </motion.div>
        );
      })}
    </motion.div>
  );
}

// ─── Custom Email Form ─────────────────────────────────────────────
interface CustomEmailFormProps {
  t: (key: string) => string;
  form: { subject: string; body: string; recipientGroup: string; userIds: number[] };
  setForm: React.Dispatch<React.SetStateAction<{ subject: string; body: string; recipientGroup: string; userIds: number[] }>>;
  sending: boolean;
  result: SendResult | null;
  onSend: () => void;
  userSearch: string;
  setUserSearch: (v: string) => void;
  searchResults: { id: number; name: string; email: string }[];
  searchLoading: boolean;
}

function CustomEmailForm({ t, form, setForm, sending, result, onSend, userSearch, setUserSearch, searchResults, searchLoading }: CustomEmailFormProps) {
  const recipientOptions = [
    { value: 'all-players', label: t('admin.email.all_players') },
    { value: 'all-coaches', label: t('admin.email.all_coaches') },
    { value: 'specific-users', label: t('admin.email.specific_users') },
  ];

  const toggleUser = (id: number) => {
    setForm((prev) => ({
      ...prev,
      userIds: prev.userIds.includes(id)
        ? prev.userIds.filter((uid) => uid !== id)
        : [...prev.userIds, id],
    }));
  };

  return (
    <div className="px-5 pb-5 border-t border-zinc-800/30 pt-4 space-y-4">
      {/* Subject */}
      <div>
        <label className="text-[10px] font-bold text-zinc-500 uppercase tracking-[0.15em] block mb-1.5">
          {t('admin.email.subject')}
        </label>
        <input
          type="text"
          value={form.subject}
          onChange={(e) => setForm((prev) => ({ ...prev, subject: e.target.value }))}
          placeholder={t('admin.email.subject')}
          className="w-full bg-zinc-950/60 border border-zinc-800 rounded-xl px-3.5 py-2.5 text-sm text-white placeholder-zinc-600 focus:outline-none focus:border-yellow-500/40 focus:ring-1 focus:ring-yellow-500/20 transition-all"
        />
      </div>

      {/* Body */}
      <div>
        <label className="text-[10px] font-bold text-zinc-500 uppercase tracking-[0.15em] block mb-1.5">
          {t('admin.email.body')}
        </label>
        <textarea
          value={form.body}
          onChange={(e) => setForm((prev) => ({ ...prev, body: e.target.value }))}
          placeholder={t('admin.email.body')}
          rows={5}
          className="w-full bg-zinc-950/60 border border-zinc-800 rounded-xl px-3.5 py-2.5 text-sm text-white placeholder-zinc-600 focus:outline-none focus:border-yellow-500/40 focus:ring-1 focus:ring-yellow-500/20 resize-none transition-all"
        />
      </div>

      {/* Recipient group */}
      <div>
        <label className="text-[10px] font-bold text-zinc-500 uppercase tracking-[0.15em] block mb-2">
          {t('admin.email.recipient_group')}
        </label>
        <div className="flex flex-col gap-2">
          {recipientOptions.map((opt) => (
            <label
              key={opt.value}
              className="flex items-center gap-3 cursor-pointer group"
            >
              <div className={`w-4 h-4 rounded-full border-2 flex items-center justify-center transition-all ${
                form.recipientGroup === opt.value
                  ? 'border-yellow-500 bg-yellow-500/20'
                  : 'border-zinc-700 group-hover:border-zinc-500'
              }`}>
                {form.recipientGroup === opt.value && (
                  <div className="w-2 h-2 rounded-full bg-yellow-500" />
                )}
              </div>
              <span className={`text-sm transition-colors ${
                form.recipientGroup === opt.value ? 'text-white font-medium' : 'text-zinc-400 group-hover:text-zinc-300'
              }`}>
                {opt.label}
              </span>
              <input
                type="radio"
                name="recipientGroup"
                value={opt.value}
                checked={form.recipientGroup === opt.value}
                onChange={(e) => setForm((prev) => ({ ...prev, recipientGroup: e.target.value, userIds: [] }))}
                className="sr-only"
              />
            </label>
          ))}
        </div>
      </div>

      {/* Specific user search */}
      <AnimatePresence>
        {form.recipientGroup === 'specific-users' && (
          <motion.div
            initial={{ height: 0, opacity: 0 }}
            animate={{ height: 'auto', opacity: 1 }}
            exit={{ height: 0, opacity: 0 }}
            transition={{ duration: 0.25 }}
            className="overflow-hidden"
          >
            <div className="space-y-3">
              {/* Selected users */}
              {form.userIds.length > 0 && (
                <div className="flex flex-wrap gap-2">
                  {form.userIds.map((uid) => {
                    const user = searchResults.find((u) => u.id === uid);
                    return (
                      <button
                        key={uid}
                        onClick={() => toggleUser(uid)}
                        className="flex items-center gap-1.5 px-2.5 py-1 bg-yellow-500/10 border border-yellow-500/20 rounded-lg text-xs text-yellow-400 hover:bg-red-500/10 hover:border-red-500/20 hover:text-red-400 transition-all"
                      >
                        {user?.name || `#${uid}`}
                        <XCircle className="w-3 h-3" />
                      </button>
                    );
                  })}
                </div>
              )}

              {/* Search input */}
              <div className="relative">
                <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-600" />
                <input
                  type="text"
                  value={userSearch}
                  onChange={(e) => setUserSearch(e.target.value)}
                  placeholder={t('admin.email.search_users')}
                  className="w-full bg-zinc-950/60 border border-zinc-800 rounded-xl pl-9 pr-3.5 py-2.5 text-sm text-white placeholder-zinc-600 focus:outline-none focus:border-yellow-500/40 focus:ring-1 focus:ring-yellow-500/20 transition-all"
                />
                {searchLoading && (
                  <Loader2 className="absolute right-3 top-1/2 -translate-y-1/2 w-4 h-4 text-zinc-500 animate-spin" />
                )}
              </div>

              {/* Search results */}
              {searchResults.length > 0 && (
                <div className="bg-zinc-950/60 border border-zinc-800 rounded-xl overflow-hidden max-h-[200px] overflow-y-auto">
                  {searchResults.map((user) => {
                    const isSelected = form.userIds.includes(user.id);
                    return (
                      <button
                        key={user.id}
                        onClick={() => toggleUser(user.id)}
                        className={`w-full flex items-center gap-3 px-3.5 py-2.5 text-left hover:bg-zinc-800/40 transition-colors border-b border-zinc-800/30 last:border-b-0 ${
                          isSelected ? 'bg-yellow-500/5' : ''
                        }`}
                      >
                        <div className={`w-3 h-3 rounded border flex items-center justify-center flex-shrink-0 transition-all ${
                          isSelected
                            ? 'bg-yellow-500 border-yellow-500'
                            : 'border-zinc-700'
                        }`}>
                          {isSelected && <CheckCircle className="w-2.5 h-2.5 text-black" />}
                        </div>
                        <div className="min-w-0 flex-1">
                          <span className="text-sm text-white truncate block">{user.name}</span>
                          <span className="text-xs text-zinc-600 truncate block">{user.email}</span>
                        </div>
                      </button>
                    );
                  })}
                </div>
              )}
            </div>
          </motion.div>
        )}
      </AnimatePresence>

      {/* Result or Send */}
      {result ? (
        <div className="flex items-center gap-3 py-2">
          <CheckCircle className="w-5 h-5 text-emerald-400 flex-shrink-0" />
          <span className="text-sm text-zinc-300">
            <span className="font-bold text-emerald-400">{result.sent}</span>{' '}
            {t('admin.email.sent')}
            {result.failed > 0 && (
              <>
                {', '}
                <span className="font-bold text-red-400">{result.failed}</span>{' '}
                {t('admin.email.failed')}
              </>
            )}
          </span>
        </div>
      ) : (
        <button
          onClick={onSend}
          disabled={sending || !form.subject.trim() || !form.body.trim()}
          className="flex items-center gap-2 px-4 py-2.5 bg-yellow-500 text-black text-xs font-bold rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-50 disabled:hover:bg-yellow-500 shadow-lg shadow-yellow-500/20"
        >
          {sending ? (
            <Loader2 className="w-3.5 h-3.5 animate-spin" />
          ) : (
            <Send className="w-3.5 h-3.5" />
          )}
          {sending ? t('admin.email.sending') : t('admin.email.send_custom')}
        </button>
      )}
    </div>
  );
}

// ─── Email History Table ───────────────────────────────────────────
interface EmailHistoryTableProps {
  t: (key: string) => string;
  data: HistoryRecord[];
  loading: boolean;
  page: number;
  totalPages: number;
  onPageChange: (p: number) => void;
}

function EmailHistoryTable({ t, data, loading, page, totalPages, onPageChange }: EmailHistoryTableProps) {
  if (loading) {
    return (
      <div className="flex items-center justify-center py-16">
        <Loader2 className="w-6 h-6 text-yellow-500/60 animate-spin" />
      </div>
    );
  }

  if (data.length === 0) {
    return (
      <div className="p-12 text-center bg-zinc-900/30 backdrop-blur-sm rounded-2xl border border-zinc-800/50 border-dashed">
        <div className="p-3 bg-zinc-800/30 rounded-xl w-fit mx-auto mb-3">
          <Inbox className="w-8 h-8 text-zinc-700" />
        </div>
        <p className="text-zinc-500 font-medium text-sm">{t('admin.email.no_history')}</p>
        <p className="text-zinc-600 text-xs mt-1">{t('admin.email.no_history_desc')}</p>
      </div>
    );
  }

  return (
    <motion.div
      className="space-y-4"
      initial={{ opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.4 }}
    >
      <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full">
            <thead>
              <tr className="border-b border-zinc-800/60">
                <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">
                  {t('admin.email.type')}
                </th>
                <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">
                  {t('admin.email.recipient')}
                </th>
                <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">
                  {t('admin.email.subject')}
                </th>
                <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">
                  {t('admin.email.status')}
                </th>
                <th className="text-left py-3 px-4 text-[10px] text-zinc-500 uppercase font-bold tracking-[0.15em]">
                  {t('admin.email.date')}
                </th>
              </tr>
            </thead>
            <motion.tbody variants={containerVariants} initial="hidden" animate="show">
              {data.map((record, i) => {
                const typeColor = TYPE_COLORS[record.emailType] || 'text-zinc-400 bg-zinc-800/40 border-zinc-700/40';
                const isSent = record.status === 'SENT' || record.status === 'sent';

                return (
                  <motion.tr
                    key={record.id}
                    variants={rowVariants}
                    className={`border-b border-zinc-800/30 hover:bg-zinc-800/20 transition-colors ${
                      i % 2 === 1 ? 'bg-zinc-900/20' : ''
                    }`}
                  >
                    {/* Type badge */}
                    <td className="py-3 px-4">
                      <span className={`px-2 py-0.5 rounded-md text-[9px] font-black uppercase border ${typeColor}`}>
                        {(record.emailType || '').replace(/-/g, ' ')}
                      </span>
                    </td>
                    {/* Recipient */}
                    <td className="py-3 px-4">
                      <div className="min-w-0">
                        <span className="text-sm font-medium text-white block truncate max-w-[160px]">
                          {record.recipientName || '\u2014'}
                        </span>
                        <span className="text-[11px] text-zinc-600 block truncate max-w-[160px]">
                          {record.recipientEmail}
                        </span>
                      </div>
                    </td>
                    {/* Subject */}
                    <td className="py-3 px-4 text-xs text-zinc-400 max-w-[200px] truncate">
                      {record.subject || '\u2014'}
                    </td>
                    {/* Status */}
                    <td className="py-3 px-4">
                      <span className={`text-[10px] font-bold uppercase flex items-center gap-1.5 ${
                        isSent ? 'text-emerald-400' : 'text-red-400'
                      }`}>
                        <span className={`w-1.5 h-1.5 rounded-full ${
                          isSent ? 'bg-emerald-400' : 'bg-red-400'
                        }`} />
                        {isSent ? t('admin.email.sent') : t('admin.email.failed')}
                      </span>
                    </td>
                    {/* Date */}
                    <td className="py-3 px-4 text-[11px] text-zinc-500 whitespace-nowrap">
                      {timeAgo(record.createdAt)}
                    </td>
                  </motion.tr>
                );
              })}
            </motion.tbody>
          </table>
        </div>
      </div>

      {/* Pagination */}
      {totalPages > 1 && (
        <div className="flex items-center justify-center gap-4">
          <button
            onClick={() => onPageChange(Math.max(0, page - 1))}
            disabled={page === 0}
            className="flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-zinc-400 hover:text-white hover:bg-zinc-800/60 rounded-lg transition-all disabled:opacity-30 disabled:hover:text-zinc-400 disabled:hover:bg-transparent"
          >
            <ChevronLeft className="w-3.5 h-3.5" />
            {t('admin.email.previous')}
          </button>
          <span className="text-xs text-zinc-500 tabular-nums">
            {t('admin.email.page_info')
              .replace('{current}', String(page + 1))
              .replace('{total}', String(totalPages))}
          </span>
          <button
            onClick={() => onPageChange(Math.min(totalPages - 1, page + 1))}
            disabled={page >= totalPages - 1}
            className="flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-zinc-400 hover:text-white hover:bg-zinc-800/60 rounded-lg transition-all disabled:opacity-30 disabled:hover:text-zinc-400 disabled:hover:bg-transparent"
          >
            {t('admin.email.next')}
            <ChevronRight className="w-3.5 h-3.5" />
          </button>
        </div>
      )}
    </motion.div>
  );
}
