import React from 'react';
import { motion } from 'motion/react';
import {
  ShieldCheck, DollarSign, ArrowUpRight, ArrowRight,
  Package, Layers, Trophy, CreditCard,
} from 'lucide-react';
import { cn } from '../../../../lib/utils';
import { api } from '../../../../lib/api';
import { useLanguage } from '../../../../lib/LanguageContext';
import { SummaryRow } from './RegistrationSteps';
import type { TournamentEvent, EventRegistration, EventPackage } from '../../../../types';

const slideUp = {
  initial: { opacity: 0, y: 20 },
  animate: { opacity: 1, y: 0, transition: { duration: 0.4, ease: [0.23, 1, 0.32, 1] as const } },
  exit: { opacity: 0, y: -12, transition: { duration: 0.2 } },
};

interface RegisteredViewProps {
  activeEvent: TournamentEvent;
  reg: EventRegistration;
  teamPackages: EventPackage[];
  token: string | null;
  teamId: number;
  regError: string;
  setRegError: (e: string) => void;
  onEdit: () => void;
}

export default function RegisteredView({
  activeEvent, reg, teamPackages, token, teamId, regError, setRegError, onEdit,
}: RegisteredViewProps) {
  const { t } = useLanguage();
  const fullyPaid = reg.paymentStatus === 'PAID';
  const canCheckout = !fullyPaid && (reg.packagePrice ?? 0) > 0;

  return (
    <motion.div {...slideUp} className="space-y-5">
      {/* Status banner */}
      <div className={cn(
        'flex items-center gap-3 p-4 rounded-xl',
        fullyPaid
          ? 'bg-emerald-500/5 border border-emerald-500/15'
          : 'bg-yellow-500/5 border border-yellow-500/15',
      )}>
        <div className={cn(
          'w-10 h-10 rounded-xl flex items-center justify-center shrink-0',
          fullyPaid ? 'bg-emerald-500/10' : 'bg-yellow-500/10',
        )}>
          <ShieldCheck className={cn('w-5 h-5', fullyPaid ? 'text-emerald-400' : 'text-yellow-500')} />
        </div>
        <div className="min-w-0">
          <p className={cn('text-sm font-black uppercase tracking-widest', fullyPaid ? 'text-emerald-400' : 'text-yellow-500')}>
            {fullyPaid ? 'Registered & Paid' : canCheckout ? t('coach.payments.due') : t('coach.payments.checkout_unavailable')}
          </p>
          <p className={cn('text-xs mt-0.5', fullyPaid ? 'text-emerald-500/60' : 'text-yellow-500/60')}>
            {fullyPaid
              ? 'Your team is confirmed for this event.'
              : canCheckout ? t('coach.payments.after_registration') : t('coach.payments.contact_organizer')}
          </p>
        </div>
      </div>

      {/* Summary card */}
      <div className="bg-zinc-900/60 border border-zinc-800/60 rounded-xl p-4 space-y-3">
        <h4 className="text-xs font-black text-zinc-400 uppercase tracking-widest">Registration Summary</h4>
        <div className="space-y-2">
          {reg.packageName && (
            <SummaryRow
              icon={<Package className="w-3.5 h-3.5" />}
              label="Package"
              value={`${reg.packageName}${reg.packagePrice ? ` — $${reg.packagePrice.toFixed(2)}` : ''}`}
            />
          )}
          {reg.divisionName && (
            <SummaryRow icon={<Layers className="w-3.5 h-3.5" />} label="Division" value={reg.divisionName} />
          )}
          <SummaryRow icon={<Trophy className="w-3.5 h-3.5" />} label="Format" value={activeEvent.format || 'N/A'} />
          <SummaryRow
            icon={<CreditCard className="w-3.5 h-3.5" />}
            label="Payment"
            value={reg.paymentStatus || 'UNPAID'}
            valueClass={fullyPaid ? 'text-emerald-400' : 'text-yellow-500'}
          />
        </div>
      </div>

      {/* Action buttons */}
      <div className="space-y-3">
        {canCheckout && (
          <button
            onClick={async () => {
              if (!token || !teamId || !reg.id) return;
              try {
                const data = await api.payments.checkoutTeamEntry(teamId, reg.id);
                if (data.url) window.location.href = data.url;
                else setRegError(t('coach.payments.err_checkout'));
              } catch (err) {
                setRegError(err instanceof Error ? err.message : t('coach.payments.err_checkout'));
              }
            }}
            className="w-full py-3.5 rounded-xl text-xs font-black uppercase tracking-widest bg-yellow-500 text-black hover:bg-yellow-400 shadow-lg shadow-yellow-500/10 flex items-center justify-center gap-2 transition-all"
          >
            <DollarSign className="w-4 h-4" />
            Pay Team Entry {reg.packagePrice ? `($${reg.packagePrice.toFixed(2)})` : ''}
          </button>
        )}

        {/* Upgrade package button */}
        {fullyPaid && reg.packageId && teamPackages.length > 0 && (() => {
          const higherPkg = teamPackages.find(p => p.price && reg.packagePrice && p.price > reg.packagePrice);
          if (!higherPkg) return null;
          const diff = (higherPkg.price || 0) - (reg.packagePrice || 0);
          return (
            <button
              onClick={async () => {
                if (!token || !teamId || !reg.id) return;
                try {
                  const data = await api.payments.checkoutUpgradePackage({ teamId, eventRegistrationId: reg.id, newPackageId: higherPkg.id });
                  if (data.url) window.location.href = data.url;
                  else setRegError('Upgrade unavailable');
                } catch { setRegError('Failed to start upgrade checkout'); }
              }}
              className="w-full py-3 rounded-xl text-xs font-black uppercase tracking-widest bg-emerald-500/10 text-emerald-400 hover:bg-emerald-500/20 border border-emerald-500/20 flex items-center justify-center gap-2 transition-all"
            >
              <ArrowUpRight className="w-4 h-4" /> Upgrade to {higherPkg.name} (+${diff.toFixed(2)})
            </button>
          );
        })()}

        <button
          onClick={onEdit}
          className="w-full py-3 rounded-xl text-xs font-black uppercase tracking-widest bg-zinc-800/60 text-zinc-300 hover:bg-zinc-700 border border-zinc-700/60 flex items-center justify-center gap-2 transition-all"
        >
          Edit Event Roster <ArrowRight className="w-4 h-4" />
        </button>
      </div>

      {regError && (
        <div className="bg-red-500/10 border border-red-500/20 p-3 rounded-xl">
          <p className="text-xs text-red-400 font-bold text-center">{regError}</p>
        </div>
      )}
    </motion.div>
  );
}
