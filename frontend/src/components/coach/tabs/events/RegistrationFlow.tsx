import React from 'react';
import { motion, AnimatePresence } from 'motion/react';
import {
  Layers, Package, Users, Check, CircleCheck,
} from 'lucide-react';
import { cn } from '../../../../lib/utils';
import { ProgressIndicator, StepHeader, StepNav, SummaryRow } from './RegistrationSteps';
import type { Player, EventRegistration, TournamentEvent, EventPackage } from '../../../../types';

const STEPS = ['Division', 'Roster', 'Package', 'Assign', 'Review'];

interface TeamDivision {
  id: number;
  name: string;
  playerInviteCode?: string;
}

const slideUp = {
  initial: { opacity: 0, y: 20 },
  animate: { opacity: 1, y: 0, transition: { duration: 0.4, ease: [0.23, 1, 0.32, 1] as const } },
  exit: { opacity: 0, y: -12, transition: { duration: 0.2 } },
};

interface RegistrationFlowProps {
  regStep: number;
  setRegStep: (s: number) => void;
  activeEvent: TournamentEvent;
  setActiveEvent: (e: TournamentEvent | null) => void;
  divisions: TeamDivision[];
  selectedDivisionId: number | null;
  handleDivisionSelect: (divId: number | null) => void;
  fullRoster: Player[];
  roster: Player[];
  verified: Player[];
  unverified: Player[];
  selectedDivisionName?: string;
  teamPackages: EventPackage[];
  selectedPackageId: number | null;
  setSelectedPackageId: (id: number | null) => void;
  selectedPackage?: EventPackage;
  assignedPlayers: number[];
  toggleAssignedPlayer: (id: number) => void;
  registrations: EventRegistration[];
  events: TournamentEvent[];
  handleRegister: () => void;
  regError: string;
  isEditMode: boolean;
}

export default function RegistrationFlow({
  regStep, setRegStep, activeEvent, setActiveEvent,
  divisions, selectedDivisionId, handleDivisionSelect,
  fullRoster, roster, verified, unverified, selectedDivisionName,
  teamPackages, selectedPackageId, setSelectedPackageId, selectedPackage,
  assignedPlayers, toggleAssignedPlayer,
  registrations, events,
  handleRegister, regError, isEditMode,
}: RegistrationFlowProps) {
  return (
    <div className="space-y-6">
      {/* ── Progress bar ── */}
      <ProgressIndicator current={regStep} steps={STEPS} />

      <AnimatePresence mode="wait">
        {/* ── Step 0: Division ── */}
        {regStep === 0 && (
          <motion.div key="step-0" {...slideUp} className="space-y-5">
            <StepHeader
              number={1}
              title="Select Division"
              subtitle="Choose the division you're registering. Only players in this division will be shown."
            />
            {divisions.length === 0 ? (
              <div className="bg-yellow-500/5 border border-yellow-500/15 p-5 rounded-xl text-center">
                <p className="text-sm text-yellow-500 font-bold">No divisions found</p>
                <p className="text-xs text-zinc-500 mt-1">Proceeding with full roster.</p>
              </div>
            ) : (
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                {divisions.map(div => {
                  const isSelected = selectedDivisionId === div.id;
                  const playerCount = fullRoster.filter((p: Player) => {
                    const dn = p.divisionName || '';
                    return dn.toLowerCase() === div.name.toLowerCase();
                  }).length;

                  return (
                    <motion.button
                      key={div.id}
                      whileTap={{ scale: 0.98 }}
                      onClick={() => handleDivisionSelect(div.id)}
                      className={cn(
                        'p-4 rounded-xl border text-left transition-all duration-200',
                        isSelected
                          ? 'bg-yellow-500/10 border-yellow-500/30 shadow-lg shadow-yellow-500/5'
                          : 'bg-zinc-800/40 border-zinc-700/50 hover:border-zinc-600',
                      )}
                    >
                      <div className="flex items-center gap-3">
                        <div className={cn(
                          'w-11 h-11 rounded-xl flex items-center justify-center transition-colors',
                          isSelected ? 'bg-yellow-500/20' : 'bg-zinc-700/50',
                        )}>
                          <Layers className={cn('w-5 h-5', isSelected ? 'text-yellow-500' : 'text-zinc-400')} />
                        </div>
                        <div className="flex-1 min-w-0">
                          <p className={cn('text-sm font-bold', isSelected ? 'text-yellow-500' : 'text-white')}>{div.name}</p>
                          <p className="text-[10px] text-zinc-500 mt-0.5">{playerCount} players</p>
                        </div>
                        {isSelected && (
                          <motion.div initial={{ scale: 0 }} animate={{ scale: 1 }}>
                            <CircleCheck className="w-5 h-5 text-yellow-500" />
                          </motion.div>
                        )}
                      </div>
                    </motion.button>
                  );
                })}
              </div>
            )}
            <StepNav
              onBack={() => { setActiveEvent(null); setRegStep(0); }}
              onNext={() => setRegStep(1)}
              backLabel="Cancel"
              nextDisabled={divisions.length > 0 && !selectedDivisionId}
            />
          </motion.div>
        )}

        {/* ── Step 1: Roster ── */}
        {regStep === 1 && (
          <motion.div key="step-1" {...slideUp} className="space-y-5">
            <StepHeader
              number={2}
              title="Roster Snapshot"
              subtitle={
                selectedDivisionName
                  ? `${selectedDivisionName} division: ${roster.length} players (${verified.length} verified)`
                  : `${roster.length} players (${verified.length} verified, ${unverified.length} unverified)`
              }
            />
            {roster.length > 0 ? (
              <div className="bg-zinc-900/60 border border-zinc-800/50 rounded-xl overflow-hidden">
                <div className="max-h-56 overflow-y-auto divide-y divide-zinc-800/40">
                  {roster.map((p: Player) => (
                    <div key={p.id} className="flex items-center justify-between px-4 py-2.5">
                      <div className="flex items-center gap-3 min-w-0">
                        <div className="w-8 h-8 rounded-lg bg-zinc-800 flex items-center justify-center shrink-0">
                          <span className="text-xs font-black text-zinc-400 uppercase">
                            {(p.firstName || p.name || '?')[0]}
                          </span>
                        </div>
                        <span className="text-sm text-white font-bold truncate">
                          {p.name || `${p.firstName || ''} ${p.lastName || ''}`}
                        </span>
                      </div>
                      <span className={cn(
                        'text-[10px] font-black uppercase tracking-widest shrink-0 ml-2',
                        p.isVerified ? 'text-emerald-400' : 'text-red-400',
                      )}>
                        {p.isVerified ? 'Verified' : 'Unverified'}
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            ) : (
              <div className="bg-red-500/5 border border-red-500/15 p-5 rounded-xl text-center">
                <p className="text-sm text-red-400 font-bold">No players found in this division</p>
                <p className="text-xs text-zinc-500 mt-1">Go back and select a different division.</p>
              </div>
            )}
            <StepNav onBack={() => setRegStep(0)} onNext={() => setRegStep(2)} nextDisabled={roster.length === 0} />
          </motion.div>
        )}

        {/* ── Step 2: Package ── */}
        {regStep === 2 && (
          <motion.div key="step-2" {...slideUp} className="space-y-5">
            <StepHeader
              number={3}
              title="Select Package"
              subtitle="Choose a registration package for your team."
            />
            {teamPackages.length === 0 ? (
              <div className="bg-yellow-500/5 border border-yellow-500/15 p-5 rounded-xl text-center">
                <p className="text-sm text-yellow-500 font-bold">No packages available</p>
                <p className="text-xs text-zinc-500 mt-1">Contact an admin to set up pricing packages.</p>
              </div>
            ) : (
              <div className="grid grid-cols-1 gap-3">
                {teamPackages.map((pkg: EventPackage) => {
                  const isSelected = selectedPackageId === pkg.id;
                  return (
                    <motion.button
                      key={pkg.id}
                      whileTap={{ scale: 0.98 }}
                      onClick={() => setSelectedPackageId(pkg.id)}
                      className={cn(
                        'relative p-5 rounded-xl border-2 text-left transition-all duration-200',
                        isSelected
                          ? 'border-yellow-500 bg-yellow-500/5 shadow-lg shadow-yellow-500/5'
                          : 'border-zinc-700/50 bg-zinc-800/30 hover:border-zinc-600',
                      )}
                    >
                      <div className="flex items-start justify-between gap-4">
                        <div className="flex-1 min-w-0">
                          <div className="flex items-center gap-2">
                            <h5 className="font-black text-white uppercase tracking-wider text-sm">{pkg.name}</h5>
                            {pkg.isDefault && (
                              <span className="text-[9px] font-bold uppercase tracking-widest text-yellow-500 bg-yellow-500/10 px-1.5 py-0.5 rounded">
                                Popular
                              </span>
                            )}
                          </div>
                          {pkg.description && <p className="text-xs text-zinc-400 mt-1.5 leading-relaxed">{pkg.description}</p>}
                          {pkg.includes && (
                            <div className="mt-3 space-y-1.5">
                              {pkg.includes.split(',').map((item: string, i: number) => (
                                <div key={i} className="flex items-center gap-2 text-xs text-zinc-400">
                                  <Check className="w-3 h-3 text-emerald-400 shrink-0" />
                                  <span>{item.trim()}</span>
                                </div>
                              ))}
                            </div>
                          )}
                        </div>
                        <div className="text-right shrink-0">
                          <p className="text-2xl font-black text-yellow-500">${(pkg.price || 0).toFixed(2)}</p>
                          <p className="text-[10px] text-zinc-500 mt-0.5">per team</p>
                        </div>
                      </div>
                      {isSelected && (
                        <motion.div
                          initial={{ scale: 0 }}
                          animate={{ scale: 1 }}
                          className="absolute top-3 right-3"
                        >
                          <CircleCheck className="w-5 h-5 text-yellow-500" />
                        </motion.div>
                      )}
                    </motion.button>
                  );
                })}
              </div>
            )}
            <StepNav onBack={() => setRegStep(1)} onNext={() => setRegStep(3)} nextDisabled={!selectedPackageId && teamPackages.length > 0} />
          </motion.div>
        )}

        {/* ── Step 3: Assign Players ── */}
        {regStep === 3 && (
          <motion.div key="step-3" {...slideUp} className="space-y-5">
            <StepHeader
              number={4}
              title="Assign Players"
              subtitle={`Select players for this event. ${assignedPlayers.length} assigned so far.`}
            />

            {/* Select all / clear */}
            <div className="flex items-center justify-between">
              <button
                onClick={() => {
                  if (assignedPlayers.length === roster.length) {
                    roster.forEach((p: Player) => {
                      if (assignedPlayers.includes(p.id)) toggleAssignedPlayer(p.id);
                    });
                  } else {
                    roster.forEach((p: Player) => {
                      if (!assignedPlayers.includes(p.id)) toggleAssignedPlayer(p.id);
                    });
                  }
                }}
                className="text-xs font-bold text-yellow-500 hover:text-yellow-400 transition-colors uppercase tracking-widest"
              >
                {assignedPlayers.length === roster.length ? 'Deselect All' : 'Select All'}
              </button>
              <span className="text-xs text-zinc-500 font-bold tabular-nums">
                {assignedPlayers.length} / {roster.length}
              </span>
            </div>

            <div className="bg-zinc-900/60 border border-zinc-800/50 rounded-xl overflow-hidden">
              <div className="max-h-64 overflow-y-auto divide-y divide-zinc-800/40">
                {roster.map((p: Player) => {
                  const isAssigned = assignedPlayers.includes(p.id);
                  const otherEvents = registrations.filter((r: EventRegistration) => {
                    const regEventId = r.eventId || r.event_id;
                    if (regEventId === activeEvent.id) return false;
                    // New TeamView uses assignedPlayerIds; legacy shape used assignedPlayers.
                    const ids = r.assignedPlayerIds || r.assignedPlayers || [];
                    return ids.includes(p.id);
                  });
                  const clashEventNames = otherEvents.map((r: EventRegistration) => {
                    const ev = events.find((e: TournamentEvent) => e.id === (r.eventId || r.event_id));
                    return ev?.name || 'another event';
                  });

                  return (
                    <label
                      key={p.id}
                      className={cn(
                        'flex items-center justify-between px-4 py-3 cursor-pointer transition-colors',
                        isAssigned ? 'bg-yellow-500/5' : 'hover:bg-zinc-800/50',
                      )}
                    >
                      <div className="flex items-center gap-3 min-w-0">
                        <div className={cn(
                          'w-5 h-5 rounded border-2 flex items-center justify-center shrink-0 transition-all',
                          isAssigned
                            ? 'bg-yellow-500 border-yellow-500'
                            : 'border-zinc-600 bg-transparent',
                        )}>
                          {isAssigned && <Check className="w-3 h-3 text-black" />}
                        </div>
                        <div className="min-w-0">
                          <span className="text-sm text-white font-bold block truncate">
                            {p.name || `${p.firstName || ''} ${p.lastName || ''}`}
                          </span>
                          {clashEventNames.length > 0 && (
                            <span className="text-[10px] text-orange-400 block mt-0.5">
                              Also assigned to: {clashEventNames.join(', ')}
                            </span>
                          )}
                        </div>
                      </div>
                      <span className={cn(
                        'text-[10px] font-bold uppercase shrink-0 ml-2',
                        p.isVerified ? 'text-emerald-400' : 'text-zinc-500',
                      )}>
                        {p.isVerified ? 'Verified' : 'Unverified'}
                      </span>
                      <input
                        type="checkbox"
                        checked={isAssigned}
                        onChange={() => toggleAssignedPlayer(p.id)}
                        className="sr-only"
                      />
                    </label>
                  );
                })}
              </div>
            </div>
            <StepNav onBack={() => setRegStep(2)} onNext={() => setRegStep(4)} />
          </motion.div>
        )}

        {/* ── Step 4: Review ── */}
        {regStep === 4 && (
          <motion.div key="step-4" {...slideUp} className="space-y-5">
            <StepHeader
              number={5}
              title="Review & Confirm"
              subtitle="Double-check your registration details before confirming."
            />

            <div className="bg-zinc-900/60 border border-zinc-800/50 rounded-xl p-5 space-y-3">
              {selectedDivisionName && (
                <SummaryRow icon={<Layers className="w-3.5 h-3.5" />} label="Division" value={selectedDivisionName} />
              )}
              {selectedPackage && (
                <SummaryRow
                  icon={<Package className="w-3.5 h-3.5" />}
                  label="Package"
                  value={`${selectedPackage.name} — $${(selectedPackage.price || 0).toFixed(2)}`}
                  valueClass="text-yellow-500"
                />
              )}
              <SummaryRow
                icon={<Users className="w-3.5 h-3.5" />}
                label="Players Assigned"
                value={`${assignedPlayers.length}`}
              />
            </div>

            <div className="bg-blue-500/5 border border-blue-500/15 p-4 rounded-xl">
              <p className="text-xs text-blue-400 text-center leading-relaxed">
                <span className="font-bold">Payment is handled separately</span> in the Payments tab after registration.
              </p>
            </div>

            <StepNav
              onBack={() => setRegStep(3)}
              onNext={handleRegister}
              nextLabel={isEditMode ? 'Update Registration' : 'Confirm Registration'}
            />

            {regError && (
              <div className="bg-red-500/10 border border-red-500/20 p-3 rounded-xl">
                <p className="text-xs text-red-400 font-bold text-center">{regError}</p>
              </div>
            )}
          </motion.div>
        )}

        {/* ── Step 5: Success ── */}
        {regStep === 5 && (
          <motion.div
            key="step-5"
            initial={{ opacity: 0, scale: 0.95 }}
            animate={{ opacity: 1, scale: 1 }}
            transition={{ duration: 0.5, ease: [0.23, 1, 0.32, 1] }}
            className="text-center py-6 space-y-5"
          >
            {/* Animated success icon */}
            <motion.div
              initial={{ scale: 0, rotate: -180 }}
              animate={{ scale: 1, rotate: 0 }}
              transition={{ delay: 0.15, duration: 0.6, type: 'spring', stiffness: 200 }}
              className="mx-auto w-20 h-20 rounded-full bg-emerald-500/10 border-2 border-emerald-500/20 flex items-center justify-center"
            >
              <motion.div
                initial={{ scale: 0 }}
                animate={{ scale: 1 }}
                transition={{ delay: 0.4, duration: 0.3, type: 'spring' }}
              >
                <CircleCheck className="w-10 h-10 text-emerald-400" />
              </motion.div>
            </motion.div>

            <div>
              <h4 className="text-2xl font-black text-white uppercase italic tracking-tighter">
                Registration Complete
              </h4>
              <p className="text-sm text-zinc-400 mt-2 max-w-xs mx-auto">
                Your team has been registered for <span className="text-white font-bold">{activeEvent.name}</span>.
              </p>
            </div>

            <motion.div
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: 0.3 }}
              className="bg-zinc-900/60 border border-zinc-800/50 rounded-xl p-4 space-y-2 text-left max-w-sm mx-auto"
            >
              {selectedDivisionName && (
                <SummaryRow icon={<Layers className="w-3.5 h-3.5" />} label="Division" value={selectedDivisionName} />
              )}
              {selectedPackage && (
                <SummaryRow
                  icon={<Package className="w-3.5 h-3.5" />}
                  label="Package"
                  value={`${selectedPackage.name} — $${(selectedPackage.price || 0).toFixed(2)}`}
                />
              )}
              <SummaryRow icon={<Users className="w-3.5 h-3.5" />} label="Players" value={`${assignedPlayers.length} assigned`} valueClass="text-emerald-400" />
            </motion.div>

            <motion.div
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              transition={{ delay: 0.5 }}
              className="bg-yellow-500/5 border border-yellow-500/15 p-3 rounded-xl max-w-sm mx-auto"
            >
              <p className="text-xs text-yellow-500 font-bold text-center">
                Complete payment in Payments tab to confirm your spot.
              </p>
            </motion.div>

            <motion.button
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: 0.6 }}
              whileTap={{ scale: 0.97 }}
              onClick={() => { setActiveEvent(null); setRegStep(0); }}
              className="px-8 py-3 rounded-xl text-xs font-black uppercase tracking-widest bg-yellow-500 text-black hover:bg-yellow-400 shadow-lg shadow-yellow-500/10 transition-all"
            >
              Done
            </motion.button>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}
