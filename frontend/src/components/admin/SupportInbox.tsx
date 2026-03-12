import React, { useState, useEffect, useCallback } from 'react';
import { MessageSquare, Mail, Phone, Clock, CheckCircle, XCircle, RefreshCw, Inbox } from 'lucide-react';
import { API_URL as API } from '../../lib/api';

export default function SupportInbox() {
  const token = localStorage.getItem('dtached_token');
  const [tickets, setTickets] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const [processing, setProcessing] = useState<number | null>(null);

  const loadTickets = useCallback(async () => {
    if (!token) return;
    try {
      const res = await fetch(`${API}/admin/coach-applications`, {
        headers: { Authorization: `Bearer ${token}` },
      });
      if (res.ok) {
        const all = await res.json();
        // Filter to only general contact submissions
        const contacts = (all || []).filter(
          (a: any) => a.notes && a.notes.startsWith('[GENERAL CONTACT]')
        );
        setTickets(contacts);
      }
    } catch { /* ignore */ }
    setLoading(false);
  }, [token]);

  useEffect(() => { loadTickets(); }, [loadTickets]);

  const handleAction = async (id: number, action: 'approve' | 'reject') => {
    setProcessing(id);
    try {
      await fetch(`${API}/admin/coach-applications/${id}/${action}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify({ notes: action === 'approve' ? 'Reviewed' : 'Dismissed' }),
      });
      await loadTickets();
    } catch { /* ignore */ }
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

  const timeAgo = (dateStr: string) => {
    if (!dateStr) return '';
    const diff = Date.now() - new Date(dateStr).getTime();
    const mins = Math.floor(diff / 60000);
    if (mins < 60) return `${mins}m ago`;
    const hrs = Math.floor(mins / 60);
    if (hrs < 24) return `${hrs}h ago`;
    const days = Math.floor(hrs / 24);
    return `${days}d ago`;
  };

  const statusBadge = (status: string) => {
    switch (status) {
      case 'APPLIED': return <span className="px-2 py-0.5 bg-yellow-500/10 text-yellow-400 text-[9px] font-black uppercase rounded-full">New</span>;
      case 'APPROVED': return <span className="px-2 py-0.5 bg-green-500/10 text-green-400 text-[9px] font-black uppercase rounded-full">Reviewed</span>;
      case 'REJECTED': return <span className="px-2 py-0.5 bg-zinc-500/10 text-zinc-500 text-[9px] font-black uppercase rounded-full">Dismissed</span>;
      default: return null;
    }
  };

  if (loading) {
    return (
      <div className="flex items-center justify-center py-20">
        <div className="w-8 h-8 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
      </div>
    );
  }

  const newTickets = tickets.filter(t => t.status === 'APPLIED');
  const resolvedTickets = tickets.filter(t => t.status !== 'APPLIED');

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-3">
          <MessageSquare className="w-5 h-5 text-cyan-400" />
          <h3 className="text-lg font-black text-white italic uppercase tracking-tighter">Support Inbox</h3>
          {newTickets.length > 0 && (
            <span className="px-2.5 py-0.5 bg-cyan-500/10 text-cyan-400 text-[10px] font-black rounded-full border border-cyan-500/20">
              {newTickets.length} new
            </span>
          )}
        </div>
        <button
          onClick={() => { setLoading(true); loadTickets(); }}
          className="flex items-center gap-1.5 px-3 py-1.5 bg-zinc-800 border border-zinc-700 rounded-xl text-[10px] font-bold text-zinc-300 uppercase hover:border-zinc-600 transition-all"
        >
          <RefreshCw className="w-3 h-3" /> Refresh
        </button>
      </div>

      {tickets.length === 0 ? (
        <div className="flex flex-col items-center justify-center py-16 text-center">
          <Inbox className="w-16 h-16 text-zinc-700 mb-4" />
          <p className="text-zinc-500 text-sm font-bold">No support messages yet</p>
          <p className="text-zinc-600 text-xs mt-1">Messages from the General Contact form will appear here.</p>
        </div>
      ) : (
        <>
          {/* New tickets */}
          {newTickets.length > 0 && (
            <div className="space-y-3">
              <p className="text-[10px] font-black text-yellow-500 uppercase tracking-[0.3em]">New Messages ({newTickets.length})</p>
              {newTickets.map(ticket => {
                const { subject, message } = parseNotes(ticket.notes || '');
                return (
                  <div key={ticket.id} className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-5 space-y-3">
                    <div className="flex items-start justify-between gap-4">
                      <div className="min-w-0">
                        <div className="flex items-center gap-2 mb-1">
                          {statusBadge(ticket.status)}
                          <span className="text-[9px] text-zinc-500 flex items-center gap-1">
                            <Clock className="w-3 h-3" /> {timeAgo(ticket.createdAt)}
                          </span>
                        </div>
                        <p className="text-sm font-bold text-white">{ticket.fullName || 'Anonymous'}</p>
                        <div className="flex items-center gap-3 mt-1">
                          <span className="text-[10px] text-zinc-400 flex items-center gap-1">
                            <Mail className="w-3 h-3" /> {ticket.email}
                          </span>
                          {ticket.phone && (
                            <span className="text-[10px] text-zinc-400 flex items-center gap-1">
                              <Phone className="w-3 h-3" /> {ticket.phone}
                            </span>
                          )}
                        </div>
                      </div>
                    </div>

                    {subject && (
                      <div>
                        <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest mb-1">Subject</p>
                        <p className="text-sm text-yellow-400 font-bold capitalize">{subject}</p>
                      </div>
                    )}

                    {message && (
                      <div>
                        <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest mb-1">Message</p>
                        <p className="text-sm text-zinc-300 whitespace-pre-wrap bg-zinc-900/50 border border-zinc-800 rounded-xl p-3">{message}</p>
                      </div>
                    )}

                    <div className="flex items-center gap-2 pt-2 border-t border-zinc-800">
                      <button
                        onClick={() => handleAction(ticket.id, 'approve')}
                        disabled={processing === ticket.id}
                        className="flex items-center gap-1.5 px-4 py-2 bg-green-500/10 text-green-400 text-[10px] font-bold uppercase rounded-xl hover:bg-green-500/20 transition-all disabled:opacity-50"
                      >
                        <CheckCircle className="w-3.5 h-3.5" /> Mark Reviewed
                      </button>
                      <button
                        onClick={() => handleAction(ticket.id, 'reject')}
                        disabled={processing === ticket.id}
                        className="flex items-center gap-1.5 px-4 py-2 bg-zinc-700/50 text-zinc-400 text-[10px] font-bold uppercase rounded-xl hover:bg-zinc-700 transition-all disabled:opacity-50"
                      >
                        <XCircle className="w-3.5 h-3.5" /> Dismiss
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          )}

          {/* Resolved tickets */}
          {resolvedTickets.length > 0 && (
            <div className="space-y-3">
              <p className="text-[10px] font-black text-zinc-500 uppercase tracking-[0.3em]">Resolved ({resolvedTickets.length})</p>
              {resolvedTickets.map(ticket => {
                const { subject, message } = parseNotes(ticket.notes || '');
                return (
                  <div key={ticket.id} className="bg-zinc-800/30 border border-zinc-800 rounded-2xl p-4 space-y-2 opacity-60">
                    <div className="flex items-center justify-between">
                      <div className="flex items-center gap-2">
                        {statusBadge(ticket.status)}
                        <span className="text-xs font-bold text-zinc-400">{ticket.fullName || 'Anonymous'}</span>
                        <span className="text-[10px] text-zinc-500">— {ticket.email}</span>
                      </div>
                      <span className="text-[9px] text-zinc-600">{timeAgo(ticket.createdAt)}</span>
                    </div>
                    {subject && <p className="text-xs text-zinc-500"><strong>Subject:</strong> {subject}</p>}
                    {message && <p className="text-xs text-zinc-600 truncate">{message}</p>}
                  </div>
                );
              })}
            </div>
          )}
        </>
      )}
    </div>
  );
}
