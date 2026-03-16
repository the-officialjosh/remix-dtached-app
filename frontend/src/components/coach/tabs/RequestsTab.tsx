import React, { useState, useEffect } from 'react';
import { UserPlus, Check, X, Clock, ArrowRight, MailPlus, AlertCircle, Layers } from 'lucide-react';
import { API_URL as API } from '../../../lib/api';

export default function RequestsTab({ team, pendingJoins, onUpdate, onNavigate, isHeadCoach = false }: { team: any, pendingJoins: any[], onUpdate: () => void, onNavigate?: (tab: string) => void, isHeadCoach?: boolean }) {
  const [subTab, setSubTab] = useState<'incoming' | 'outgoing'>('incoming');
  const token = localStorage.getItem('dtached_token');
  const authJson = { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` };
  const [confirmAction, setConfirmAction] = useState<{ id: number; action: 'approve' | 'reject' } | null>(null);
  const [toast, setToast] = useState('');
  const [processing, setProcessing] = useState(false);
  const [divisionOverrides, setDivisionOverrides] = useState<Record<number, number | null>>({});
  const [divisions, setDivisions] = useState<any[]>([]);

  // Outgoing interests state
  const [interests, setInterests] = useState<any[]>([]);
  const [interestsLoading, setInterestsLoading] = useState(false);

  const showToast = (msg: string) => {
    setToast(msg);
    setTimeout(() => setToast(''), 3000);
  };

  // Load divisions for reassignment dropdown
  useEffect(() => {
    if (!team?.id || !token || !isHeadCoach) return;
    const loadDivisions = async () => {
      try {
        const res = await fetch(`${API}/teams/${team.id}/divisions`, {
          headers: { Authorization: `Bearer ${token}` },
        });
        if (res.ok) setDivisions(await res.json());
      } catch { /* ignore */ }
    };
    loadDivisions();
  }, [team?.id, token, isHeadCoach]);

  const handleRequest = async (requestId: number, action: 'approve' | 'reject') => {
    setProcessing(true);
    try {
      const res = await fetch(`${API}/my/team/requests/${requestId}/${action}`, { method: 'PUT', headers: authJson });
      if (!res.ok) {
        const data = await res.json().catch(() => ({}));
        throw new Error(data.message || `Failed to ${action}`);
      }
      setConfirmAction(null);
      showToast(action === 'approve' ? 'Player approved and added to roster' : 'Request declined');
      onUpdate();
    } catch (err: any) {
      showToast(err.message || `Failed to ${action}`);
    }
    setProcessing(false);
  };

  // Fetch outgoing interests when switching to outgoing tab
  const loadInterests = async () => {
    if (!team?.id || !token) return;
    setInterestsLoading(true);
    try {
      const res = await fetch(`${API}/interests/team/${team.id}`, {
        headers: { Authorization: `Bearer ${token}` },
      });
      if (res.ok) {
        setInterests(await res.json());
      }
    } catch {
      // silently fail
    }
    setInterestsLoading(false);
  };

  useEffect(() => {
    if (subTab === 'outgoing') loadInterests();
  }, [subTab, team?.id]);

  if (!team) return null;
  const isLocked = team.rosterLocked || false;

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">Join Requests</h3>
      </div>

      {toast && (
        <div className="flex items-center gap-2 bg-green-500/10 border border-green-500/20 px-4 py-3 rounded-xl text-sm text-green-400 animate-[fadeIn_0.2s]">
          <Check className="w-4 h-4 shrink-0" /> {toast}
        </div>
      )}

      <div className="flex gap-2 border-b border-zinc-800 pb-2">
        <button
          onClick={() => setSubTab('incoming')}
          className={`px-4 py-2 text-xs font-bold uppercase rounded-xl transition-all ${
            subTab === 'incoming' ? 'bg-yellow-500 text-black' : 'text-zinc-500 hover:text-white hover:bg-zinc-800'
          }`}
        >
          Incoming Inquiries
          {pendingJoins.length > 0 && (
            <span className={`ml-2 px-1.5 py-0.5 text-[9px] rounded-full ${subTab === 'incoming' ? 'bg-black text-yellow-500' : 'bg-zinc-700 text-white'}`}>
              {pendingJoins.length}
            </span>
          )}
        </button>
        <button
          onClick={() => setSubTab('outgoing')}
          className={`px-4 py-2 text-xs font-bold uppercase rounded-xl transition-all ${
            subTab === 'outgoing' ? 'bg-yellow-500 text-black' : 'text-zinc-500 hover:text-white hover:bg-zinc-800'
          }`}
        >
          Outgoing Interest
          {interests.length > 0 && subTab !== 'outgoing' && (
            <span className="ml-2 px-1.5 py-0.5 text-[9px] rounded-full bg-zinc-700 text-white">
              {interests.length}
            </span>
          )}
        </button>
      </div>

      {isLocked && subTab === 'incoming' && (
        <div className="bg-orange-500/10 border border-orange-500/20 px-4 py-3 rounded-xl">
          <p className="text-sm text-orange-400">Your roster is locked. You can review requests, but you cannot finalize adding players to your active roster.</p>
        </div>
      )}

      {subTab === 'incoming' && (
        <div className="space-y-3">
          {pendingJoins.length === 0 ? (
            <div className="text-center py-12 border border-dashed border-zinc-800 rounded-2xl">
              <UserPlus className="w-12 h-12 text-zinc-700 mx-auto mb-3" />
              <p className="text-zinc-500 text-sm">No incoming join requests right now.</p>
            </div>
          ) : (
            pendingJoins.map((req: any) => (
              <div key={req.id} className="bg-zinc-800/50 border border-zinc-800 p-4 rounded-xl space-y-3">
                <div className="flex items-center justify-between">
                  <div>
                    <div className="flex items-center gap-2">
                      <p className="font-bold text-white">{req.userName}</p>
                      <span className="text-[10px] font-mono text-zinc-500">{req.userEmail}</span>
                    </div>
                    <div className="flex items-center gap-2 mt-1">
                      {req.position && (
                        <span className="text-[10px] font-bold text-yellow-500 uppercase">{req.position}</span>
                      )}
                      {req.divisions && req.divisions.length > 0 ? (
                        req.divisions.map((div: string) => (
                          <span key={div} className="text-[10px] font-bold text-blue-400 bg-blue-500/10 border border-blue-500/20 px-2 py-0.5 rounded-full">{div}</span>
                        ))
                      ) : (
                        <span className="text-[10px] font-bold text-zinc-500 uppercase tracking-widest">Via Invite Code</span>
                      )}
                    </div>
                  </div>
                  <div className="flex items-center gap-2">
                    {isHeadCoach ? (
                      confirmAction?.id === req.id ? (
                        <>
                          <span className="text-[10px] text-zinc-400">{confirmAction.action === 'approve' ? 'Add to roster?' : 'Decline?'}</span>
                          <button onClick={() => handleRequest(req.id, confirmAction.action)} disabled={processing} className="px-3 py-1.5 bg-yellow-500 text-black text-[9px] font-bold uppercase rounded-lg disabled:opacity-50">{processing ? '...' : 'Yes'}</button>
                          <button onClick={() => setConfirmAction(null)} className="px-3 py-1.5 bg-zinc-700 text-zinc-300 text-[9px] font-bold uppercase rounded-lg">No</button>
                        </>
                      ) : (
                        <>
                          <button
                            onClick={() => setConfirmAction({ id: req.id, action: 'reject' })}
                            className="w-10 h-10 flex items-center justify-center bg-zinc-800 text-zinc-400 rounded-xl hover:bg-red-500/10 hover:text-red-400 transition-colors"
                          >
                            <X className="w-4 h-4" />
                          </button>
                          <button
                            onClick={() => setConfirmAction({ id: req.id, action: 'approve' })}
                            disabled={isLocked}
                            className="w-10 h-10 flex items-center justify-center bg-zinc-800 text-zinc-400 rounded-xl hover:bg-green-500/10 hover:text-green-400 disabled:opacity-50 disabled:cursor-not-allowed transition-colors"
                            title={isLocked ? "Unlock roster to approve" : "Approve and add to roster"}
                          >
                            <Check className="w-4 h-4" />
                          </button>
                        </>
                      )
                    ) : (
                      <span className="text-[10px] text-zinc-500 italic">Head Coach approval required</span>
                    )}
                  </div>
                </div>

                {/* Division reassignment — HEAD_COACH only */}
                {isHeadCoach && divisions.length > 0 && (
                  <div className="flex items-center gap-2 pt-2 border-t border-zinc-700/50">
                    <Layers className="w-3.5 h-3.5 text-zinc-500" />
                    <span className="text-[10px] text-zinc-500 font-bold uppercase">Assign to Division:</span>
                    <select
                      value={divisionOverrides[req.id] ?? ''}
                      onChange={(e) => setDivisionOverrides(prev => ({ ...prev, [req.id]: e.target.value ? Number(e.target.value) : null }))}
                      className="bg-zinc-900 border border-zinc-700 rounded-lg px-2 py-1 text-[10px] text-white font-bold outline-none cursor-pointer"
                    >
                      <option value="">Keep current</option>
                      {divisions.map((d: any) => (
                        <option key={d.id} value={d.id}>{d.name}</option>
                      ))}
                    </select>
                  </div>
                )}
              </div>
            ))
          )}
        </div>
      )}

      {subTab === 'outgoing' && (
        <div className="space-y-3">
          {interestsLoading ? (
            <div className="flex justify-center py-12">
              <div className="w-6 h-6 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
            </div>
          ) : interests.length === 0 ? (
            <div className="text-center py-12 border border-dashed border-zinc-800 rounded-2xl">
              <Clock className="w-12 h-12 text-zinc-700 mx-auto mb-3" />
              <p className="text-zinc-500 text-sm">No outgoing interest sent to free agents yet.</p>
              <p className="text-[10px] text-zinc-600 mt-1">Use the Free Agent Market to scout and express interest in players.</p>
              <button
                onClick={() => onNavigate?.('freeagents')}
                className="mt-4 px-4 py-2 bg-zinc-800 text-white text-xs font-bold uppercase rounded-lg border border-zinc-700 hover:bg-zinc-700 flex items-center gap-2 mx-auto">
                Find Free Agents <ArrowRight className="w-3 h-3" />
              </button>
            </div>
          ) : (
            <>
              <p className="text-xs text-zinc-500">{interests.length} interest{interests.length !== 1 ? 's' : ''} sent</p>
              {interests.map((interest: any) => {
                const player = interest.player;
                const statusColor = interest.status === 'MATCHED' ? 'text-green-400 bg-green-500/10' :
                                    interest.status === 'PENDING' ? 'text-amber-400 bg-amber-500/10' :
                                    interest.status === 'REJECTED' ? 'text-red-400 bg-red-500/10' :
                                    'text-zinc-400 bg-zinc-800';
                return (
                  <div key={interest.id} className="bg-zinc-800/50 border border-zinc-800 p-4 rounded-xl flex items-center justify-between">
                    <div className="flex items-center gap-3">
                      <div className="w-10 h-10 bg-zinc-700 rounded-xl overflow-hidden flex items-center justify-center shrink-0">
                        {player?.photoUrl ? (
                          <img src={player.photoUrl} alt="" className="w-full h-full object-cover" />
                        ) : (
                          <span className="text-sm font-bold text-zinc-500">{player?.firstName?.[0]}{player?.lastName?.[0]}</span>
                        )}
                      </div>
                      <div>
                        <p className="font-bold text-white">{player?.firstName} {player?.lastName}</p>
                        <div className="flex items-center gap-2 mt-0.5">
                          <span className="text-[10px] font-bold text-yellow-500 uppercase">{player?.position || '—'}</span>
                          {player?.city && <span className="text-[10px] text-zinc-500">{player.city}</span>}
                        </div>
                      </div>
                    </div>
                    <div className="flex items-center gap-3">
                      <span className={`text-[10px] font-bold uppercase tracking-widest px-2 py-1 rounded ${statusColor}`}>
                        {interest.status}
                      </span>
                      {interest.createdAt && (
                        <span className="text-[10px] text-zinc-600">{new Date(interest.createdAt).toLocaleDateString()}</span>
                      )}
                    </div>
                  </div>
                );
              })}
            </>
          )}
        </div>
      )}
    </div>
  );
}
