import type { SupportTicket } from "../../../types";
import React, { useState, useEffect, useCallback, useRef, useMemo } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import {
  Clock, CheckCircle, XCircle, RefreshCw, Send,
  ArrowLeft, Inbox, MailOpen, User, ChevronRight,
} from 'lucide-react';
import { api } from '../../../lib/apiService';
import { timeAgo } from '../../../lib/timeAgo';
import { useLanguage } from '../../../lib/LanguageContext';

// ─── Tab type ──────────────────────────────────────────────────────
type Tab = 'new' | 'resolved';

// ─── Component ─────────────────────────────────────────────────────
export default function SupportInbox() {
  const { t } = useLanguage();
  const [tickets, setTickets] = useState<SupportTicket[]>([]);
  const [loading, setLoading] = useState(true);
  const [processing, setProcessing] = useState<number | null>(null);
  const [activeTab, setActiveTab] = useState<Tab>('new');
  const [selectedTicket, setSelectedTicket] = useState<SupportTicket | null>(null);
  const [replyText, setReplyText] = useState('');
  const [sending, setSending] = useState(false);
  const [sentIds, setSentIds] = useState<Set<number>>(new Set());
  const textareaRef = useRef<HTMLTextAreaElement>(null);

  // ─── Data loading ────────────────────────────────────────────────
  const loadTickets = useCallback(async () => {
    try {
      const all: SupportTicket[] = await api.admin.getCoachApplications();
      const contacts = (all || []).filter(
        (a: SupportTicket) => a.notes && a.notes.startsWith('[GENERAL CONTACT]')
      );
      setTickets(contacts);
    } catch (err) {
      console.warn('Failed to load tickets:', (err as Error).message);
    }
    setLoading(false);
  }, []);

  useEffect(() => { loadTickets(); }, [loadTickets]);

  // ─── Actions ─────────────────────────────────────────────────────
  const handleAction = async (id: number, action: 'approve' | 'reject') => {
    setProcessing(id);
    try {
      const body = { notes: action === 'approve' ? 'Reviewed' : 'Dismissed' };
      await (action === 'approve'
        ? api.admin.approveCoachApplication(id, body)
        : api.admin.rejectCoachApplication(id, body));
      await loadTickets();
      // If the actioned ticket is selected, deselect it
      if (selectedTicket?.id === id) {
        setSelectedTicket(null);
      }
    } catch (err) {
      console.warn('Failed to process ticket action:', (err as Error).message);
    }
    setProcessing(null);
  };

  const parseNotes = (notes: string) => {
    const lines = notes.split('\n');
    let subject = '';
    let message = '';
    let inMessage = false;
    for (const line of lines) {
      if (line.startsWith('Subject: ')) subject = line.replace('Subject: ', '');
      else if (line === 'Message:') inMessage = true;
      else if (inMessage) message += (message ? '\n' : '') + line;
    }
    return { subject, message };
  };

  const handleSendReply = async (ticket: SupportTicket) => {
    if (!replyText.trim()) return;
    setSending(true);
    try {
      const { subject, message } = parseNotes(ticket.notes || '');
      await api.admin.sendSupportReply({
        to: ticket.email,
        recipientName: ticket.fullName || t('admin.inbox.fallback_recipient'),
        originalSubject: subject || t('admin.inbox.fallback_subject'),
        originalMessage: message || '',
        replyBody: replyText.trim(),
      });
      setSentIds(prev => new Set([...prev, ticket.id]));
      setReplyText('');
    } catch (err) {
      console.warn('Failed to send reply:', (err as Error).message);
    }
    setSending(false);
  };

  // ─── Derived data ────────────────────────────────────────────────
  const newTickets = useMemo(() => tickets.filter(t => t.status === 'APPLIED'), [tickets]);
  const resolvedTickets = useMemo(() => tickets.filter(t => t.status !== 'APPLIED'), [tickets]);
  const visibleTickets = activeTab === 'new' ? newTickets : resolvedTickets;

  // ─── Loading state ───────────────────────────────────────────────
  if (loading) {
    return (
      <div className="flex items-center justify-center py-20">
        <div className="w-8 h-8 border-2 border-cyan-500/20 border-t-cyan-500 rounded-full animate-spin" />
      </div>
    );
  }

  // ─── Detail / Reply view ─────────────────────────────────────────
  if (selectedTicket) {
    const { subject, message } = parseNotes(selectedTicket.notes || '');
    const isNew = selectedTicket.status === 'APPLIED';
    const wasSent = sentIds.has(selectedTicket.id);

    return (
      <motion.div
        initial={{ opacity: 0, x: 20 }}
        animate={{ opacity: 1, x: 0 }}
        exit={{ opacity: 0, x: 20 }}
        transition={{ duration: 0.25, ease: [0.25, 0.1, 0.25, 1] }}
        className="space-y-5"
      >
        {/* Back nav */}
        <button
          onClick={() => { setSelectedTicket(null); setReplyText(''); }}
          className="flex items-center gap-2 text-zinc-400 hover:text-white text-sm transition-colors group"
        >
          <ArrowLeft className="w-4 h-4 group-hover:-translate-x-0.5 transition-transform" />
          {t('admin.inbox.back')}
        </button>

        {/* Message header card */}
        <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-5 sm:p-6">
          <div className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-3">
            <div className="min-w-0 flex-1">
              {/* Subject */}
              <h2 className="text-lg sm:text-xl font-bold text-white leading-tight mb-3">
                {subject || t('admin.inbox.no_subject')}
              </h2>
              {/* Sender info */}
              <div className="flex items-center gap-3">
                <div className="w-9 h-9 rounded-full bg-gradient-to-br from-cyan-500/20 to-blue-500/20 border border-cyan-500/10 flex items-center justify-center flex-shrink-0">
                  <User className="w-4 h-4 text-cyan-400" />
                </div>
                <div className="min-w-0">
                  <p className="text-sm font-semibold text-white truncate">
                    {selectedTicket.fullName || t('admin.inbox.anonymous')}
                  </p>
                  <p className="text-xs text-zinc-500 truncate">{selectedTicket.email}</p>
                </div>
              </div>
            </div>
            {/* Meta */}
            <div className="flex items-center gap-3 sm:flex-col sm:items-end sm:gap-2">
              <span className="text-xs text-zinc-500 flex items-center gap-1.5">
                <Clock className="w-3.5 h-3.5" />
                {timeAgo(selectedTicket.createdAt || '')}
              </span>
              {isNew ? (
                <span className="text-[10px] font-semibold text-cyan-400 tracking-wide uppercase">{t('admin.inbox.status_new')}</span>
              ) : (
                <span className="text-[10px] font-semibold text-zinc-500 tracking-wide uppercase">{t('admin.inbox.status_resolved')}</span>
              )}
            </div>
          </div>
        </div>

        {/* Message body */}
        <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-5 sm:p-6">
          <p className="text-sm text-zinc-300 leading-relaxed whitespace-pre-wrap">
            {message || t('admin.inbox.no_message')}
          </p>
          {selectedTicket.phone && (
            <p className="mt-4 pt-4 border-t border-zinc-800/50 text-xs text-zinc-500">
              {t('admin.inbox.phone')}: {selectedTicket.phone}
            </p>
          )}
        </div>

        {/* Reply sent confirmation */}
        <AnimatePresence>
          {wasSent && (
            <motion.div
              initial={{ opacity: 0, y: -8 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -8 }}
              className="flex items-center gap-2 px-4 py-3 bg-emerald-500/5 border border-emerald-500/20 rounded-xl"
            >
              <CheckCircle className="w-4 h-4 text-emerald-400 flex-shrink-0" />
              <span className="text-sm text-emerald-400">{t('admin.inbox.reply_sent')}</span>
            </motion.div>
          )}
        </AnimatePresence>

        {/* Reply textarea */}
        <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-4 sm:p-5">
          <label className="text-xs font-medium text-zinc-400 block mb-2">
            {t('admin.inbox.reply_label')} {selectedTicket.fullName || selectedTicket.email}
          </label>
          <textarea
            ref={textareaRef}
            value={replyText}
            onChange={(e) => setReplyText(e.target.value)}
            placeholder={t('admin.inbox.reply_placeholder')}
            rows={5}
            className="w-full bg-zinc-950/60 border border-zinc-800 rounded-xl p-3.5 text-sm text-white placeholder-zinc-600 focus:outline-none focus:border-cyan-500/40 focus:ring-1 focus:ring-cyan-500/20 resize-none transition-all"
          />
          <div className="flex items-center justify-between mt-3">
            <div className="flex items-center gap-2">
              <button
                onClick={() => handleSendReply(selectedTicket)}
                disabled={sending || !replyText.trim()}
                className="flex items-center gap-2 px-5 py-2.5 bg-cyan-500 text-white text-sm font-medium rounded-xl hover:bg-cyan-400 transition-all disabled:opacity-40 disabled:hover:bg-cyan-500"
              >
                <Send className="w-3.5 h-3.5" />
                {sending ? t('admin.inbox.sending') : t('admin.inbox.send_reply')}
              </button>
            </div>
            {/* Actions for new tickets */}
            {isNew && (
              <div className="flex items-center gap-2">
                <button
                  onClick={() => handleAction(selectedTicket.id, 'approve')}
                  disabled={processing === selectedTicket.id}
                  className="flex items-center gap-1.5 px-3 py-2 text-emerald-400 text-xs font-medium rounded-lg hover:bg-emerald-500/10 transition-all disabled:opacity-40"
                >
                  <CheckCircle className="w-3.5 h-3.5" /> {t('admin.inbox.resolve')}
                </button>
                <button
                  onClick={() => handleAction(selectedTicket.id, 'reject')}
                  disabled={processing === selectedTicket.id}
                  className="flex items-center gap-1.5 px-3 py-2 text-zinc-500 text-xs font-medium rounded-lg hover:bg-zinc-800 transition-all disabled:opacity-40"
                >
                  <XCircle className="w-3.5 h-3.5" /> {t('admin.inbox.dismiss')}
                </button>
              </div>
            )}
          </div>
        </div>
      </motion.div>
    );
  }

  // ─── Inbox list view ─────────────────────────────────────────────
  return (
    <div className="space-y-5">
      {/* Header */}
      <div className="flex items-center justify-between">
        <h3 className="text-lg font-bold text-white">{t('admin.inbox.title')}</h3>
        <button
          onClick={() => { setLoading(true); loadTickets(); }}
          className="flex items-center gap-1.5 px-3 py-1.5 text-zinc-400 text-xs font-medium rounded-lg hover:bg-zinc-800 hover:text-zinc-200 transition-all"
        >
          <RefreshCw className="w-3.5 h-3.5" /> {t('admin.inbox.refresh')}
        </button>
      </div>

      {/* Tabs */}
      <div className="flex items-center border-b border-zinc-800/60">
        {(['new', 'resolved'] as Tab[]).map((tab) => {
          const isActive = activeTab === tab;
          const count = tab === 'new' ? newTickets.length : resolvedTickets.length;
          return (
            <button
              key={tab}
              onClick={() => setActiveTab(tab)}
              className={`relative px-4 py-2.5 text-sm font-medium transition-colors ${
                isActive ? 'text-white' : 'text-zinc-500 hover:text-zinc-300'
              }`}
            >
              <span className="flex items-center gap-2">
                {tab === 'new' ? t('admin.inbox.tab_new') : t('admin.inbox.tab_resolved')}
                {count > 0 && (
                  <span className={`text-[11px] tabular-nums ${
                    isActive
                      ? tab === 'new' ? 'text-cyan-400' : 'text-zinc-400'
                      : 'text-zinc-600'
                  }`}>
                    {count}
                  </span>
                )}
              </span>
              {/* Active underline */}
              {isActive && (
                <motion.div
                  layoutId="inbox-tab-underline"
                  className="absolute bottom-0 left-0 right-0 h-[2px] bg-cyan-500 rounded-full"
                  transition={{ type: 'spring', stiffness: 400, damping: 30 }}
                />
              )}
            </button>
          );
        })}
      </div>

      {/* Content */}
      <AnimatePresence mode="wait">
        {visibleTickets.length === 0 ? (
          <motion.div
            key="empty"
            initial={{ opacity: 0, y: 8 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -8 }}
            transition={{ duration: 0.2 }}
            className="flex flex-col items-center justify-center py-16 text-center"
          >
            {/* Subtle illustration */}
            <div className="relative mb-5">
              <div className="w-16 h-16 rounded-2xl bg-zinc-900/60 border border-zinc-800/40 flex items-center justify-center">
                {activeTab === 'new' ? (
                  <Inbox className="w-7 h-7 text-zinc-700" />
                ) : (
                  <MailOpen className="w-7 h-7 text-zinc-700" />
                )}
              </div>
              {/* Decorative dot */}
              <div className="absolute -top-1 -right-1 w-3 h-3 rounded-full bg-zinc-800 border-2 border-zinc-900" />
            </div>
            <p className="text-sm font-medium text-zinc-400">
              {activeTab === 'new'
                ? t('admin.inbox.empty_new')
                : t('admin.inbox.empty_resolved')}
            </p>
            <p className="text-xs text-zinc-600 mt-1 max-w-[240px]">
              {activeTab === 'new'
                ? t('admin.inbox.empty_new_desc')
                : t('admin.inbox.empty_resolved_desc')}
            </p>
          </motion.div>
        ) : (
          <motion.div
            key={activeTab}
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            transition={{ duration: 0.15 }}
            className="space-y-2"
          >
            {visibleTickets.map((ticket, index) => (
              <MessageCard
                key={ticket.id}
                ticket={ticket}
                index={index}
                isResolved={activeTab === 'resolved'}
                wasSent={sentIds.has(ticket.id)}
                onSelect={() => setSelectedTicket(ticket)}
                parseNotes={parseNotes}
                t={t}
              />
            ))}
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}

// ─── Message Card ──────────────────────────────────────────────────
interface MessageCardProps {
  ticket: SupportTicket;
  index: number;
  isResolved: boolean;
  wasSent: boolean;
  onSelect: () => void;
  parseNotes: (notes: string) => { subject: string; message: string };
  t: (key: string) => string;
}

const MessageCard: React.FC<MessageCardProps> = ({
  ticket,
  index,
  isResolved,
  wasSent,
  onSelect,
  parseNotes,
  t,
}) => {
  const { subject, message } = parseNotes(ticket.notes || '');

  return (
    <motion.button
      initial={{ opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{
        duration: 0.3,
        delay: index * 0.04,
        ease: [0.25, 0.1, 0.25, 1],
      }}
      onClick={onSelect}
      className={`w-full text-left group bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-4 sm:p-5 transition-all hover:bg-zinc-900/60 hover:border-zinc-700/60 ${
        isResolved ? 'opacity-70 hover:opacity-90' : ''
      }`}
    >
      <div className="flex items-start gap-3 sm:gap-4">
        {/* Avatar */}
        <div className={`w-9 h-9 rounded-full flex items-center justify-center flex-shrink-0 mt-0.5 ${
          isResolved
            ? 'bg-zinc-800/60 border border-zinc-700/40'
            : 'bg-gradient-to-br from-cyan-500/15 to-blue-500/15 border border-cyan-500/10'
        }`}>
          <User className={`w-4 h-4 ${isResolved ? 'text-zinc-600' : 'text-cyan-400/80'}`} />
        </div>

        {/* Content */}
        <div className="min-w-0 flex-1">
          {/* Top row: name + email + timestamp */}
          <div className="flex items-baseline justify-between gap-2 mb-1">
            <div className="min-w-0 flex items-baseline gap-2">
              <span className={`text-sm font-semibold truncate ${
                isResolved ? 'text-zinc-400' : 'text-white'
              }`}>
                {ticket.fullName || t('admin.inbox.anonymous')}
              </span>
              <span className="text-xs text-zinc-600 truncate hidden sm:inline">
                {ticket.email}
              </span>
            </div>
            <span className="text-[11px] text-zinc-600 tabular-nums whitespace-nowrap flex-shrink-0">
              {timeAgo(ticket.createdAt || '')}
            </span>
          </div>

          {/* Subject */}
          <p className={`text-sm font-medium truncate mb-1 ${
            isResolved ? 'text-zinc-500' : 'text-zinc-200'
          }`}>
            {subject || t('admin.inbox.no_subject')}
          </p>

          {/* Message preview — 2 lines max */}
          <p className="text-xs text-zinc-500 line-clamp-2 leading-relaxed">
            {message || t('admin.inbox.no_message')}
          </p>

          {/* Bottom meta row */}
          <div className="flex items-center gap-3 mt-2.5">
            {/* Status indicator — subtle text, not a pill */}
            {!isResolved && (
              <span className="flex items-center gap-1 text-[11px] text-cyan-500/70 font-medium">
                <span className="w-1.5 h-1.5 rounded-full bg-cyan-500/60" />
                {t('admin.inbox.status_new')}
              </span>
            )}
            {isResolved && ticket.status === 'APPROVED' && (
              <span className="flex items-center gap-1 text-[11px] text-zinc-600 font-medium">
                <CheckCircle className="w-3 h-3" />
                {t('admin.inbox.status_resolved')}
              </span>
            )}
            {isResolved && ticket.status === 'REJECTED' && (
              <span className="flex items-center gap-1 text-[11px] text-zinc-600 font-medium">
                <XCircle className="w-3 h-3" />
                {t('admin.inbox.status_dismissed')}
              </span>
            )}
            {wasSent && (
              <span className="flex items-center gap-1 text-[11px] text-emerald-500/70 font-medium">
                <Send className="w-3 h-3" />
                {t('admin.inbox.status_replied')}
              </span>
            )}
            {/* Mobile email fallback */}
            <span className="text-[11px] text-zinc-600 truncate sm:hidden">
              {ticket.email}
            </span>
          </div>
        </div>

        {/* Chevron */}
        <ChevronRight className="w-4 h-4 text-zinc-700 group-hover:text-zinc-500 transition-colors mt-1 flex-shrink-0" />
      </div>
    </motion.button>
  );
};
