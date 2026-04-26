import React, { useState, useEffect, useRef } from 'react';
import { Bell, Check, CheckCheck, X } from 'lucide-react';
import { api } from '../../lib/api';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';
import { timeAgo } from '../../lib/timeAgo';

interface NotificationItem {
  id: number;
  type: string;
  title: string;
  message: string;
  isRead: boolean;
  createdAt: string;
  link?: string;
}

export default function NotificationBell() {
  const [open, setOpen] = useState(false);
  const [notifications, setNotifications] = useState<NotificationItem[]>([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [loading, setLoading] = useState(false);
  const ref = useRef<HTMLDivElement>(null);
  const { token } = useAuth();
  const { t } = useLanguage();

  const fetchUnreadCount = async () => {
    // Bail if the session is already known to be dead — silentRefresh sets
    // this flag in AuthContext when the refresh token is rejected. Without
    // this guard the 30s poll keeps firing and spamming the console with
    // "Jwt expired" 401s for the rest of the page lifetime.
    if (sessionStorage.getItem('dtached_session_expired') === 'true') return;
    try {
      const data = await api.notifications.getUnreadCount();
      setUnreadCount(data.count ?? 0);
    } catch (err) {
      // 401 is the expected "auth dropped mid-poll" path — AuthContext is
      // already handling logout. Don't add to the console pile.
      const e = err as { status?: number; message?: string };
      if (e.status !== 401) console.warn('Failed to load unread count:', e.message);
    }
  };

  const fetchNotifications = async () => {
    setLoading(true);
    try {
      const data = await api.notifications.list();
      setNotifications(data);
    } catch (err) {
      const e = err as { status?: number; message?: string };
      if (e.status !== 401) console.warn('Failed to load notifications:', e.message);
    }
    setLoading(false);
  };

  const markRead = async (id: number) => {
    try {
      await api.notifications.markRead(id);
    } catch { /* ignore */ }
    setNotifications(prev => prev.map(n => n.id === id ? { ...n, isRead: true } : n));
    setUnreadCount(prev => Math.max(0, prev - 1));
  };

  const markAllRead = async () => {
    try {
      await api.notifications.markAllRead();
    } catch { /* ignore */ }
    setNotifications(prev => prev.map(n => ({ ...n, isRead: true })));
    setUnreadCount(0);
  };

  // Poll unread count every 30s
  useEffect(() => {
    if (!token) return;
    fetchUnreadCount();
    const interval = setInterval(fetchUnreadCount, 30000);
    return () => clearInterval(interval);
  }, [token]);

  // Load notifications when dropdown opens
  useEffect(() => {
    if (open) fetchNotifications();
  }, [open]);

  // Close on click outside
  useEffect(() => {
    const handler = (e: MouseEvent) => {
      if (ref.current && !ref.current.contains(e.target as Node)) setOpen(false);
    };
    document.addEventListener('mousedown', handler);
    return () => document.removeEventListener('mousedown', handler);
  }, []);

  const typeIcon = (type: string) => {
    switch (type) {
      case 'TEAM_JOIN': return '👥';
      case 'PLAYER_JOIN': return '🏈';
      case 'PAYMENT_REMINDER': return '💳';
      case 'EVENT_REMINDER': return '📅';
      case 'ROLE_CHANGE': return '🔄';
      default: return '🔔';
    }
  };



  return (
    <div ref={ref} className="relative">
      <button
        onClick={() => setOpen(!open)}
        className="relative p-2 rounded-xl bg-zinc-800/50 hover:bg-zinc-700 transition-colors"
      >
        <Bell className="w-5 h-5 text-zinc-400" />
        {unreadCount > 0 && (
          <span className="absolute -top-1 -right-1 min-w-[18px] h-[18px] bg-yellow-500 text-zinc-950 text-[9px] font-black rounded-full flex items-center justify-center px-1">
            {unreadCount > 99 ? '99+' : unreadCount}
          </span>
        )}
      </button>

      {open && (
        <div className="absolute right-0 top-full mt-2 w-[360px] max-w-[calc(100vw-2rem)] bg-zinc-900 border border-zinc-700 rounded-2xl shadow-2xl z-50 overflow-hidden">
          {/* Header */}
          <div className="flex items-center justify-between px-4 py-3 border-b border-zinc-800">
            <h4 className="text-[11px] font-black text-white uppercase tracking-widest">{t('notifications.title')}</h4>
            <div className="flex items-center gap-2">
              {unreadCount > 0 && (
                <button onClick={markAllRead} className="text-[9px] text-yellow-500 font-bold uppercase hover:text-yellow-400 flex items-center gap-1">
                  <CheckCheck className="w-3 h-3" /> {t('notifications.read_all')}
                </button>
              )}
              <button onClick={() => setOpen(false)} className="text-zinc-500 hover:text-white"><X className="w-3.5 h-3.5" /></button>
            </div>
          </div>

          {/* List */}
          <div className="max-h-[400px] overflow-y-auto">
            {loading ? (
              <div className="flex justify-center py-8">
                <div className="w-5 h-5 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
              </div>
            ) : notifications.length === 0 ? (
              <div className="py-12 text-center">
                <Bell className="w-8 h-8 text-zinc-700 mx-auto mb-2" />
                <p className="text-zinc-600 text-xs">{t('notifications.empty')}</p>
              </div>
            ) : (
              notifications.map(n => (
                <div
                  key={n.id}
                  onClick={() => !n.isRead && markRead(n.id)}
                  className={`px-4 py-3 border-b border-zinc-800/50 hover:bg-zinc-800/50 transition-colors cursor-pointer flex gap-3 ${!n.isRead ? 'bg-zinc-800/30' : ''}`}
                >
                  <span className="text-lg flex-shrink-0 mt-0.5">{typeIcon(n.type)}</span>
                  <div className="flex-1 min-w-0">
                    <div className="flex items-center justify-between gap-2">
                      <p className={`text-xs font-bold truncate ${n.isRead ? 'text-zinc-400' : 'text-white'}`}>{n.title}</p>
                      <span className="text-[9px] text-zinc-600 flex-shrink-0">{timeAgo(n.createdAt)}</span>
                    </div>
                    {n.message && <p className="text-[10px] text-zinc-500 mt-0.5 line-clamp-2">{n.message}</p>}
                  </div>
                  {!n.isRead && (
                    <div className="w-2 h-2 rounded-full bg-yellow-500 flex-shrink-0 mt-1.5" />
                  )}
                </div>
              ))
            )}
          </div>
        </div>
      )}
    </div>
  );
}
