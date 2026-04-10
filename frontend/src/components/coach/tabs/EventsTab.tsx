import type { Team, Player, TeamStaffMember, EventRegistration, TournamentEvent, PaymentTier } from '../../../types';
import React, { useState, useEffect } from 'react';
import { CalendarCheck, ArrowRight, ShieldCheck, AlertTriangle, MapPin, DollarSign, Users, Check, ChevronLeft, Layers } from 'lucide-react';
import { API_URL as API } from '../../../lib/api';
import { useAuth } from '../../../lib/AuthContext';

const STEPS = ['Division', 'Roster', 'Coverage', 'Slots', 'Assign', 'Review'];

interface TeamDivision {
  id: number;
  name: string;
  playerInviteCode?: string;
}

export default function EventsTab({ team }: { team: Team }) {
  const [events, setEvents] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const [activeEvent, setActiveEvent] = useState<any>(null);
  const [registrations, setRegistrations] = useState<any[]>([]);
  const [regStep, setRegStep] = useState(0);
  const [isEditMode, setIsEditMode] = useState(false);
  const [tiers, setTiers] = useState<any[]>([]);
  const [regError, setRegError] = useState('');

  // Division selection
  const [divisions, setDivisions] = useState<TeamDivision[]>([]);
  const [selectedDivisionId, setSelectedDivisionId] = useState<number | null>(null);

  // Coverage selections
  const [coveredPlayers, setCoveredPlayers] = useState<number[]>([]);
  const [slotCount, setSlotCount] = useState(0);
  const [assignedPlayers, setAssignedPlayers] = useState<number[]>([]);

  const { token } = useAuth();

  const DIV_ORDER: Record<string, number> = { 'elite': 0, '18u': 1, '16u': 2, '14u': 3 };

  useEffect(() => {
    const load = async () => {
      try {
        const [evRes, tiersRes] = await Promise.all([
          fetch(`${API}/events/published`),
          fetch(`${API}/payments/tiers`),
        ]);
        if (evRes.ok) setEvents(await evRes.json());
        if (tiersRes.ok) setTiers(await tiersRes.json().then(d => Array.isArray(d) ? d : []));

        if (token && team?.id) {
          const regRes = await fetch(`${API}/events/team/${team.id}/registrations`, {
            headers: { Authorization: `Bearer ${token}` }
          });
          if (regRes.ok) setRegistrations(await regRes.json());
        }
      } catch { /* ignore */ }
      setLoading(false);
    };
    load();
  }, [token, team?.id]);

  // Load divisions when team is available
  useEffect(() => {
    if (!token || !team?.id) return;
    const loadDivisions = async () => {
      try {
        const res = await fetch(`${API}/teams/${team.id}/divisions`, {
          headers: { Authorization: `Bearer ${token}` },
        });
        if (res.ok) {
          const data: TeamDivision[] = await res.json();
          data.sort((a, b) => (DIV_ORDER[a.name.toLowerCase()] ?? 99) - (DIV_ORDER[b.name.toLowerCase()] ?? 99));
          setDivisions(data);
        }
      } catch { /* ignore */ }
    };
    loadDivisions();
  }, [team?.id, token]);

  if (!team) return null;

  const fullRoster = team.roster || [];
  // Filter roster by selected division
  const roster = selectedDivisionId
    ? fullRoster.filter(( p: Player) => {
        const divName = p.divisionName || '';
        const selDiv = divisions.find(d => d.id === selectedDivisionId);
        return selDiv && divName.toLowerCase() === selDiv.name.toLowerCase();
      })
    : fullRoster;

  const unverified = roster.filter(( p: Player) => !p.isVerified && !p.isVerified);
  const verified = roster.filter(( p: Player) => p.isVerified || p.isVerified);

  const getRegistration = (eventId: number) =>
    registrations.find((r: EventRegistration) => r.eventId === eventId || r.event_id === eventId);

  const isRegistered = (eventId: number) => !!getRegistration(eventId);

  const openRegistration = (ev: TournamentEvent) => {
    setActiveEvent(ev);
    setIsEditMode(false);
    setRegStep(0);
    setSelectedDivisionId(null);
    setCoveredPlayers([]);
    setSlotCount(fullRoster.length);
    setAssignedPlayers([]);
  };

  const openEditRegistration = (ev: TournamentEvent) => {
    const reg = getRegistration(ev.id);
    if (!reg) return;
    setActiveEvent(ev);
    setIsEditMode(true);
    setRegStep(0);
    setSelectedDivisionId(reg.divisionId || null);
    setCoveredPlayers(reg.coveredPlayers || []);
    setSlotCount(reg.purchasedSlots || fullRoster.length);
    setAssignedPlayers(reg.assignedPlayers || []);
  };

  const toggleCoveredPlayer = (id: number) => {
    setCoveredPlayers(prev => prev.includes(id) ? prev.filter(p => p !== id) : [...prev, id]);
  };

  const toggleAssignedPlayer = (id: number) => {
    setAssignedPlayers(prev => {
      if (prev.includes(id)) return prev.filter(p => p !== id);
      if (prev.length >= slotCount) return prev;
      return [...prev, id];
    });
  };

  const playerCardTier = tiers.find((t: PaymentTier) => (t.name || '').toUpperCase() === 'PLAYER_CARD');
  const cardPriceCents = playerCardTier?.priceCents || playerCardTier?.price_cents || 0;
  const cardPriceDollars = cardPriceCents / 100;

  const handleRegister = async () => {
    if (!token || !team?.id || !activeEvent?.id) return;
    try {
      const payload: Record<string, unknown> = {
        teamId: team.id,
        slotCount,
        coveredPlayers,
        assignedPlayers,
        notes: ''
      };
      if (selectedDivisionId) {
        payload.divisionId = selectedDivisionId;
      }
      
      const method = isEditMode ? 'PUT' : 'POST';
      const res = await fetch(`${API}/events/${activeEvent.id}/register`, {
        method,
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token}`
        },
        body: JSON.stringify(payload)
      });
      if (res.ok) {
        setRegStep(6); // Show success step (6 because we added Division step)
        setRegError('');
        const newReg = await res.json();
        setRegistrations(prev => {
          const filtered = prev.filter(r => r.eventId !== newReg.eventId);
          return [...filtered, newReg];
        });
      } else {
        const d = await res.json().catch(() => ({}));
        setRegError(d.message || d.error || 'Failed to register/update team.');
      }
    } catch {
      setRegError('Network error while registering team.');
    }
  };

  // When division changes, reset slot count to filtered roster size
  const handleDivisionSelect = (divId: number | null) => {
    setSelectedDivisionId(divId);
    // Reset dependent state
    setCoveredPlayers([]);
    setAssignedPlayers([]);
    if (divId) {
      const selDiv = divisions.find(d => d.id === divId);
      const divRoster = fullRoster.filter(( p: Player) => {
        const divName = p.divisionName || '';
        return selDiv && divName.toLowerCase() === selDiv.name.toLowerCase();
      });
      setSlotCount(divRoster.length);
    } else {
      setSlotCount(fullRoster.length);
    }
  };

  if (loading) {
    return (
      <div className="flex justify-center py-16">
        <div className="w-6 h-6 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" />
      </div>
    );
  }

  const selectedDivisionName = divisions.find(d => d.id === selectedDivisionId)?.name;

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">Team Events</h3>
      </div>

      {!activeEvent ? (
        events.length === 0 ? (
          <div className="text-center py-12 border border-dashed border-zinc-800 rounded-2xl">
            <CalendarCheck className="w-12 h-12 text-zinc-700 mx-auto mb-3" />
            <p className="text-zinc-500 text-sm">No events published yet.</p>
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {events.map((ev) => {
              const registered = isRegistered(ev.id);
              return (
                <div key={ev.id} className="bg-zinc-800/50 border border-zinc-800 p-6 rounded-2xl flex flex-col justify-between hover:border-zinc-700 transition-colors">
                  <div>
                    <div className="flex justify-between items-start mb-2">
                      <h4 className="text-lg font-bold text-white leading-tight">{ev.name}</h4>
                      {registered ? (
                        <span className="bg-green-500/10 text-green-400 border border-green-500/20 px-2 py-0.5 rounded text-[10px] font-black uppercase tracking-widest shrink-0 ml-2">Registered</span>
                      ) : (
                        <span className="bg-yellow-500/10 text-yellow-500 border border-yellow-500/20 px-2 py-0.5 rounded text-[10px] font-black uppercase tracking-widest shrink-0 ml-2">Open</span>
                      )}
                    </div>
                    {ev.description && <p className="text-xs text-zinc-400 mb-3 line-clamp-2">{ev.description}</p>}
                    <div className="space-y-1">
                      <p className="text-zinc-500 text-sm font-bold flex items-center gap-1.5">
                        <CalendarCheck className="w-4 h-4" />
                        {ev.startDate}{ev.endDate && ev.endDate !== ev.startDate ? ` — ${ev.endDate}` : ''}
                      </p>
                      {(ev.city || ev.location) && (
                        <p className="text-zinc-500 text-sm flex items-center gap-1.5">
                          <MapPin className="w-4 h-4" /> {ev.city || ev.location}{ev.provinceState ? `, ${ev.provinceState}` : ''}
                        </p>
                      )}
                      {ev.entryFee !== null && ev.entryFee !== undefined && (
                        <p className="text-zinc-500 text-sm flex items-center gap-1.5">
                          <DollarSign className="w-4 h-4" /> ${ev.entryFee.toFixed(2)} per team
                        </p>
                      )}
                    </div>
                    <div className="flex gap-2 mt-3">
                      {ev.eventType && <span className="text-[9px] font-black uppercase tracking-widest px-2 py-0.5 rounded bg-zinc-700 text-zinc-300">{ev.eventType}</span>}
                      {ev.format && <span className="text-[9px] font-black uppercase tracking-widest px-2 py-0.5 rounded bg-zinc-700 text-zinc-300">{ev.format}</span>}
                    </div>
                  </div>
                  <button
                    onClick={() => registered ? setActiveEvent(ev) : openRegistration(ev)}
                    className={`w-full py-2.5 rounded-xl text-xs font-black uppercase tracking-widest flex items-center justify-center gap-2 transition-all mt-4 ${
                      registered ? 'bg-zinc-800 text-white hover:bg-zinc-700 border border-zinc-700' : 'bg-yellow-500 text-black hover:bg-yellow-400'
                    }`}
                  >
                    {registered ? 'View Details' : 'Start Registration'} <ArrowRight className="w-4 h-4" />
                  </button>
                </div>
              );
            })}
          </div>
        )
      ) : (
        <div className="bg-zinc-800/30 border border-zinc-800 rounded-2xl p-6">
          <button onClick={() => { setActiveEvent(null); setRegStep(0); }} className="text-zinc-500 text-xs font-bold uppercase hover:text-white mb-6">&larr; Back to Events</button>

          <div className="flex justify-between items-start mb-4">
            <div>
              <h2 className="text-3xl font-black text-white italic uppercase tracking-tighter">{activeEvent.name}</h2>
              <p className="text-zinc-400 mt-1">
                {activeEvent.startDate}{activeEvent.endDate && activeEvent.endDate !== activeEvent.startDate ? ` — ${activeEvent.endDate}` : ''}
                {activeEvent.city ? ` · ${activeEvent.city}` : ''}
              </p>
            </div>
          </div>

          {isRegistered(activeEvent.id) && !isEditMode ? (() => {
            const reg = getRegistration(activeEvent.id);
            const purchased = reg?.purchasedSlots || 0;
            const paid = reg?.paidSlots || 0;
            const unpaid = purchased - paid;
            const fullyPaid = unpaid <= 0;

            return (
              <div className="space-y-6">
                <div className={`flex items-center gap-3 p-4 rounded-xl ${fullyPaid ? 'bg-green-500/5 border border-green-500/20' : 'bg-yellow-500/5 border border-yellow-500/20'}`}>
                  <ShieldCheck className={`w-6 h-6 ${fullyPaid ? 'text-green-400' : 'text-yellow-500'}`} />
                  <div>
                    <p className={`text-sm font-bold uppercase tracking-widest ${fullyPaid ? 'text-green-400' : 'text-yellow-500'}`}>
                      {fullyPaid ? 'Registered & Paid' : 'Registered — Payment Required'}
                    </p>
                    <p className={`text-xs mt-0.5 ${fullyPaid ? 'text-green-500/70' : 'text-yellow-500/70'}`}>
                      {fullyPaid
                        ? `All ${purchased} slot(s) paid. Your team is confirmed.`
                        : `${paid}/${purchased} slot(s) paid. ${unpaid} slot(s) need payment.`
                      }
                    </p>
                  </div>
                </div>

                <div className="bg-zinc-900 border border-zinc-800 rounded-xl p-4 space-y-2">
                  <h4 className="text-sm font-bold text-white mb-2 uppercase tracking-widest">Registration Summary</h4>
                  <InfoRow label="Entry Fee" value={`$${activeEvent.entryFee?.toFixed(2) || 'N/A'}`} />
                  <InfoRow label="Slots Purchased" value={`${purchased}`} />
                  <InfoRow label="Slots Paid" value={`${paid} / ${purchased}`} />
                  {reg?.divisionName && <InfoRow label="Division" value={reg.divisionName} />}
                  <InfoRow label="Format" value={activeEvent.format || 'N/A'} />
                  <InfoRow label="Status" value={reg?.status || 'PENDING'} />
                </div>

                {unpaid > 0 && (
                  <button
                    onClick={async () => {
                      if (!token || !team?.id || !reg?.id) return;
                      try {
                        const res = await fetch(`${API}/payments/checkout/team-entry`, {
                          method: 'POST',
                          headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
                          body: JSON.stringify({ teamId: team.id, eventRegistrationId: reg.id, slotsToPay: unpaid }),
                        });
                        const data = await res.json();
                        if (data.url) window.location.href = data.url;
                        else setRegError(data.error || 'Checkout unavailable');
                      } catch { setRegError('Failed to start checkout'); }
                    }}
                    className="w-full py-3 rounded-xl text-xs font-black uppercase tracking-widest bg-yellow-500 text-black hover:bg-yellow-400 flex items-center justify-center gap-2 transition-all"
                  >
                    <DollarSign className="w-4 h-4" /> Pay for {unpaid} Slot{unpaid > 1 ? 's' : ''} {activeEvent.entryFee ? `($${(unpaid * activeEvent.entryFee).toFixed(2)})` : ''}
                  </button>
                )}

                <button
                  onClick={() => openEditRegistration(activeEvent)}
                  className="w-full py-2.5 rounded-xl text-xs font-black uppercase tracking-widest bg-zinc-800 text-white hover:bg-zinc-700 border border-zinc-700 flex items-center justify-center gap-2 transition-all"
                >
                  Edit Event Roster <ArrowRight className="w-4 h-4" />
                </button>
              </div>
            );
          })() : (
            <div className="space-y-6">
              {/* Step indicator */}
              <div className="flex border border-zinc-700 rounded-lg overflow-hidden w-full">
                {STEPS.map((step, i) => (
                  <div key={i} className={`flex-1 py-2 text-center text-[9px] font-bold uppercase tracking-widest transition-colors ${
                    i === regStep ? 'bg-yellow-500 text-black' : i < regStep ? 'bg-green-500/20 text-green-400 border-l border-zinc-800' : 'bg-zinc-900 text-zinc-500 border-l border-zinc-800'
                  }`}>
                    {i < regStep ? <Check className="w-3 h-3 inline mr-1" /> : `${i + 1}. `}{step}
                  </div>
                ))}
              </div>

              {/* Step 0: Division Selection */}
              {regStep === 0 && (
                <div className="bg-zinc-900 border border-zinc-800 rounded-xl p-6 space-y-4">
                  <h4 className="font-bold text-white text-center">Step 1: Select Division</h4>
                  <p className="text-sm text-zinc-400 text-center max-w-md mx-auto">
                    Choose the division you're registering for this event. Only players assigned to this division will be shown.
                  </p>
                  {divisions.length === 0 ? (
                    <div className="bg-yellow-500/5 border border-yellow-500/20 p-4 rounded-xl text-center">
                      <p className="text-sm text-yellow-500 font-bold">No divisions found. Proceeding with full roster.</p>
                    </div>
                  ) : (
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                      {divisions.map(div => (
                        <button
                          key={div.id}
                          onClick={() => handleDivisionSelect(div.id)}
                          className={`p-4 rounded-xl border text-left transition-all ${
                            selectedDivisionId === div.id
                              ? 'bg-yellow-500/10 border-yellow-500/30 ring-1 ring-yellow-500/20'
                              : 'bg-zinc-800/50 border-zinc-700 hover:border-zinc-600'
                          }`}
                        >
                          <div className="flex items-center gap-3">
                            <div className={`w-10 h-10 rounded-xl flex items-center justify-center ${
                              selectedDivisionId === div.id ? 'bg-yellow-500/20' : 'bg-zinc-700'
                            }`}>
                              <Layers className={`w-5 h-5 ${selectedDivisionId === div.id ? 'text-yellow-500' : 'text-zinc-400'}`} />
                            </div>
                            <div>
                              <p className={`text-sm font-bold ${selectedDivisionId === div.id ? 'text-yellow-500' : 'text-white'}`}>{div.name}</p>
                              <p className="text-[10px] text-zinc-500">
                                {fullRoster.filter(( p: Player) => {
                                  const dn = p.divisionName || '';
                                  return dn.toLowerCase() === div.name.toLowerCase();
                                }).length} players
                              </p>
                            </div>
                            {selectedDivisionId === div.id && (
                              <Check className="w-5 h-5 text-yellow-500 ml-auto" />
                            )}
                          </div>
                        </button>
                      ))}
                    </div>
                  )}
                  <StepNav
                    onBack={() => setActiveEvent(null)}
                    onNext={() => setRegStep(1)}
                    backLabel="Cancel"
                    nextDisabled={divisions.length > 0 && !selectedDivisionId}
                  />
                </div>
              )}

              {/* Step 1: Roster Snapshot */}
              {regStep === 1 && (
                <div className="bg-zinc-900 border border-zinc-800 rounded-xl p-6 space-y-4">
                  <h4 className="font-bold text-white text-center">Step 2: Roster Snapshot</h4>
                  <p className="text-sm text-zinc-400 text-center max-w-md mx-auto">
                    {selectedDivisionName ? (
                      <>Showing <span className="text-yellow-500 font-bold">{selectedDivisionName}</span> roster: </>
                    ) : ''}
                    <span className="text-white font-bold">{roster.length}</span> players ({verified.length} verified, {unverified.length} unverified).
                  </p>
                  {roster.length > 0 && (
                    <div className="max-h-48 overflow-y-auto space-y-1 bg-zinc-800/50 rounded-lg p-3">
                      {roster.map(( p: Player) => (
                        <div key={p.id} className="flex items-center justify-between text-sm py-1 border-b border-zinc-800/30 last:border-0">
                          <span className="text-white font-bold">{p.name || `${p.firstName || ''} ${p.lastName || ''}`}</span>
                          <span className={`text-[10px] font-bold uppercase ${(p.isVerified || p.isVerified) ? 'text-green-400' : 'text-red-400'}`}>
                            {(p.isVerified || p.isVerified) ? 'Verified' : 'Not Verified'}
                          </span>
                        </div>
                      ))}
                    </div>
                  )}
                  {roster.length === 0 && (
                    <div className="bg-red-500/5 border border-red-500/20 p-4 rounded-xl text-center">
                      <p className="text-sm text-red-400 font-bold">No players found in this division. Go back and select a different division.</p>
                    </div>
                  )}
                  <StepNav onBack={() => setRegStep(0)} onNext={() => setRegStep(2)} nextDisabled={roster.length === 0} />
                </div>
              )}

              {/* Step 2: Coverage Selection */}
              {regStep === 2 && (
                <div className="bg-zinc-900 border border-zinc-800 rounded-xl p-6 space-y-4">
                  <h4 className="font-bold text-white text-center">Step 3: Player Card Coverage</h4>
                  <p className="text-sm text-zinc-400 text-center max-w-md mx-auto">
                    Select unverified players whose card fee the team will cover{cardPriceDollars > 0 ? ` ($${cardPriceDollars.toFixed(2)} each)` : ''}.
                  </p>
                  {unverified.length === 0 ? (
                    <div className="bg-green-500/5 border border-green-500/20 p-4 rounded-xl text-center">
                      <p className="text-sm text-green-400 font-bold">All players are verified! No additional card coverage needed.</p>
                    </div>
                  ) : (
                    <div className="space-y-2 bg-zinc-800/50 rounded-lg p-3">
                      {unverified.map(( p: Player) => (
                        <label key={p.id} className="flex items-center justify-between p-2 rounded-lg hover:bg-zinc-800 cursor-pointer transition-colors">
                          <div className="flex items-center gap-3">
                            <input
                              type="checkbox"
                              checked={coveredPlayers.includes(p.id)}
                              onChange={() => toggleCoveredPlayer(p.id)}
                              className="w-4 h-4 accent-yellow-500"
                            />
                            <span className="text-sm text-white font-bold">{p.name || `${p.firstName || ''} ${p.lastName || ''}`}</span>
                          </div>
                          <span className="text-xs text-zinc-400">{cardPriceDollars > 0 ? `$${cardPriceDollars.toFixed(2)}` : '—'}</span>
                        </label>
                      ))}
                    </div>
                  )}
                  {coveredPlayers.length > 0 && cardPriceDollars > 0 && (
                    <p className="text-sm text-yellow-500 font-bold text-center">Card coverage total: ${(coveredPlayers.length * cardPriceDollars).toFixed(2)}</p>
                  )}
                  <StepNav onBack={() => setRegStep(1)} onNext={() => setRegStep(3)} />
                </div>
              )}

              {/* Step 3: Slot Purchase */}
              {regStep === 3 && (
                <div className="bg-zinc-900 border border-zinc-800 rounded-xl p-6 space-y-4">
                  <h4 className="font-bold text-white text-center">Step 4: Event Slots</h4>
                  <p className="text-sm text-zinc-400 text-center max-w-md mx-auto">
                    Choose how many event slots to reserve. You can buy more than your current roster if you expect new players to join.
                  </p>
                  {activeEvent.entryFee !== null && activeEvent.entryFee !== undefined && (
                    <p className="text-xs text-zinc-500 text-center">Entry fee: <span className="text-white font-bold">${activeEvent.entryFee.toFixed(2)}</span> per slot</p>
                  )}
                  <div className="flex items-center justify-center gap-4 py-4">
                    <button onClick={() => setSlotCount(Math.max(1, slotCount - 1))} className="w-10 h-10 bg-zinc-800 rounded-xl text-white font-bold text-lg hover:bg-zinc-700 border border-zinc-700">−</button>
                    <span className="text-3xl font-black text-white w-16 text-center">{slotCount}</span>
                    <button onClick={() => setSlotCount(slotCount + 1)} className="w-10 h-10 bg-zinc-800 rounded-xl text-white font-bold text-lg hover:bg-zinc-700 border border-zinc-700">+</button>
                  </div>
                  <p className="text-xs text-zinc-500 text-center">
                    {selectedDivisionName ? `${selectedDivisionName} roster` : 'Current roster'}: {roster.length} players
                  </p>
                  <StepNav onBack={() => setRegStep(2)} onNext={() => setRegStep(4)} />
                </div>
              )}

              {/* Step 4: Assign Players */}
              {regStep === 4 && (
                <div className="bg-zinc-900 border border-zinc-800 rounded-xl p-6 space-y-4">
                  <h4 className="font-bold text-white text-center">Step 5: Assign Players to Event</h4>
                  <p className="text-sm text-zinc-400 text-center max-w-md mx-auto">
                    Select which players from your {selectedDivisionName || ''} roster will participate ({assignedPlayers.length}/{slotCount} slots assigned).
                  </p>
                  <div className="space-y-2 bg-zinc-800/50 rounded-lg p-3 max-h-64 overflow-y-auto">
                    {roster.map(( p: Player) => {
                      // Clash detection: check if player is assigned to another event registration
                      const otherEvents = registrations.filter(( r: EventRegistration) =>
                        (r.eventId || r.event_id) !== activeEvent?.id &&
                        (r.assignedPlayers || []).includes(p.id)
                      );
                      const clashEventNames = otherEvents.map(( r: EventRegistration) => {
                        const ev = events.find((e: TournamentEvent) => e.id === (r.eventId || r.event_id));
                        return ev?.name || 'another event';
                      });

                      return (
                        <label key={p.id} className="flex items-center justify-between p-2 rounded-lg hover:bg-zinc-800 cursor-pointer transition-colors">
                          <div className="flex items-center gap-3">
                            <input
                              type="checkbox"
                              checked={assignedPlayers.includes(p.id)}
                              onChange={() => toggleAssignedPlayer(p.id)}
                              disabled={!assignedPlayers.includes(p.id) && assignedPlayers.length >= slotCount}
                              className="w-4 h-4 accent-yellow-500"
                            />
                            <div>
                              <span className="text-sm text-white font-bold">{p.name || `${p.firstName || ''} ${p.lastName || ''}`}</span>
                              {clashEventNames.length > 0 && (
                                <p className="text-[9px] text-orange-400 mt-0.5">
                                  ⚠ Already assigned to: {clashEventNames.join(', ')}
                                </p>
                              )}
                            </div>
                          </div>
                          <span className={`text-[10px] font-bold uppercase ${(p.isVerified || p.isVerified) ? 'text-green-400' : coveredPlayers.includes(p.id) ? 'text-yellow-500' : 'text-orange-400'}`}>
                            {(p.isVerified || p.isVerified) ? 'Verified' : coveredPlayers.includes(p.id) ? 'Team Covered' : 'Needs Card'}
                          </span>
                        </label>
                      );
                    })}
                  </div>
                  {assignedPlayers.length < slotCount && (
                    <p className="text-xs text-zinc-500 text-center">{slotCount - assignedPlayers.length} slot(s) will remain open for future players.</p>
                  )}
                  <StepNav onBack={() => setRegStep(3)} onNext={() => setRegStep(5)} />
                </div>
              )}

              {/* Step 5: Review & Confirm */}
              {regStep === 5 && (
                <div className="bg-zinc-900 border border-zinc-800 rounded-xl p-6 space-y-4">
                  <h4 className="font-bold text-white text-center">Step 6: Review & Confirm</h4>
                  <div className="space-y-2 bg-zinc-800/50 rounded-lg p-4">
                    {selectedDivisionName && <InfoRow label="Division" value={selectedDivisionName} />}
                    <InfoRow label="Slots Purchased" value={`${slotCount}`} />
                    <InfoRow label="Players Assigned" value={`${assignedPlayers.length} / ${slotCount}`} />
                    <InfoRow label="Card Coverage" value={`${coveredPlayers.length} players`} />
                    {activeEvent.entryFee !== null && activeEvent.entryFee !== undefined && (
                      <InfoRow label="Entry Fee" value={`$${activeEvent.entryFee.toFixed(2)} / slot`} />
                    )}
                  </div>
                  <div className="bg-blue-500/5 border border-blue-500/20 p-3 rounded-xl">
                    <p className="text-xs text-blue-400 text-center">
                      💳 <span className="font-bold">Payment is handled separately</span> in the <span className="font-bold text-white">Payments → Team Entry</span> tab after registration.
                    </p>
                  </div>
                  <StepNav onBack={() => setRegStep(4)} onNext={handleRegister} nextLabel="Confirm Registration" />
                  {regError && (
                    <div className="bg-red-500/10 border border-red-500/20 p-3 rounded-xl mt-3">
                      <p className="text-xs text-red-400 font-bold text-center">{regError}</p>
                    </div>
                  )}
                </div>
              )}

              {/* Step 6: Confirmation */}
              {regStep === 6 && (
                <div className="bg-zinc-900 border border-zinc-800 rounded-xl p-8 text-center space-y-4">
                  <ShieldCheck className="w-12 h-12 text-green-400 mx-auto" />
                  <h4 className="text-xl font-black text-white uppercase tracking-tighter">Registration Complete</h4>
                  <p className="text-sm text-zinc-400 max-w-sm mx-auto">
                    Your team has been registered for <span className="text-white font-bold">{activeEvent.name}</span>.
                  </p>
                  <div className="space-y-1 bg-zinc-800/50 rounded-lg p-4 text-left max-w-sm mx-auto">
                    {selectedDivisionName && <p className="text-xs text-zinc-400">Division: <span className="text-yellow-500 font-bold">{selectedDivisionName}</span></p>}
                    <p className="text-xs text-zinc-400">Slots purchased: <span className="text-white font-bold">{slotCount}</span></p>
                    <p className="text-xs text-zinc-400">Players assigned: <span className="text-green-400 font-bold">{assignedPlayers.length}</span></p>
                    <p className="text-xs text-zinc-400">Open slots (for future players): <span className="text-yellow-500 font-bold">{slotCount - assignedPlayers.length}</span></p>
                    <p className="text-xs text-zinc-400">Card coverage selected: <span className="text-white font-bold">{coveredPlayers.length}</span></p>
                  </div>
                  <div className="bg-yellow-500/5 border border-yellow-500/20 p-3 rounded-xl max-w-sm mx-auto">
                    <p className="text-xs text-yellow-500 font-bold text-center">
                      To complete payment, go to Payments → Team Entry tab.
                    </p>
                  </div>
                  <button
                    onClick={() => { setActiveEvent(null); setRegStep(0); }}
                    className="px-6 py-2 rounded-xl text-xs font-black uppercase tracking-widest bg-yellow-500 text-black hover:bg-yellow-400"
                  >
                    Done
                  </button>
                </div>
              )}
            </div>
          )}
        </div>
      )}
    </div>
  );
}

function StepNav({ onBack, onNext, backLabel, nextLabel, nextDisabled }: { onBack: () => void; onNext: () => void; backLabel?: string; nextLabel?: string; nextDisabled?: boolean }) {
  return (
    <div className="pt-4 flex justify-center gap-3">
      <button onClick={onBack} className="px-6 py-2 rounded-xl text-xs font-bold uppercase tracking-widest bg-zinc-800 text-zinc-300 hover:bg-zinc-700 flex items-center gap-1">
        <ChevronLeft className="w-3 h-3" /> {backLabel || 'Back'}
      </button>
      <button
        onClick={onNext}
        disabled={nextDisabled}
        className="px-6 py-2 rounded-xl text-xs font-black uppercase tracking-widest bg-yellow-500 text-black hover:bg-yellow-400 shadow-lg shadow-yellow-500/20 flex items-center gap-1 disabled:opacity-50 disabled:cursor-not-allowed"
      >
        {nextLabel || 'Continue'} <ArrowRight className="w-3 h-3" />
      </button>
    </div>
  );
}

function InfoRow({ label, value, bold }: { label: string; value: string; bold?: boolean }) {
  return (
    <div className="flex items-center justify-between text-sm py-1">
      <span className="text-zinc-400">{label}</span>
      <span className={`${bold ? 'text-yellow-500 font-black text-lg' : 'text-white font-bold'}`}>{value}</span>
    </div>
  );
}
