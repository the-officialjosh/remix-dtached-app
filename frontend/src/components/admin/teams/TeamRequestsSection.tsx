import React from 'react';
import {
  CheckCircle, XCircle, ClipboardCheck, Shield, MapPin, Mail,
} from 'lucide-react';
import { cn, approvalStatusClasses } from '../../../lib/utils';
import { useLanguage } from '../../../lib/LanguageContext';
import type { OnboardRequest } from '../../../types';

interface TeamRequestsSectionProps {
  onboardRequests: OnboardRequest[];
  filteredOnboard: OnboardRequest[];
  onboardFilter: string;
  setOnboardFilter: (f: string) => void;
  approveOnboarding: (id: number) => void;
  rejectOnboarding: (id: number) => void;
}

export default function TeamRequestsSection({
  onboardRequests, filteredOnboard, onboardFilter, setOnboardFilter,
  approveOnboarding, rejectOnboarding,
}: TeamRequestsSectionProps) {
  const { t } = useLanguage();
  return (
    <div className="space-y-6">
      {/* Summary Stats */}
      <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
        {[
          { label: t('admin.teams_section.total'), value: onboardRequests.length, color: 'text-white', bg: 'bg-zinc-800/50 border-zinc-700' },
          { label: t('admin.teams_section.pending'), value: onboardRequests.filter(r => r.status === 'APPLIED').length, color: 'text-yellow-500', bg: 'bg-yellow-500/5 border-yellow-500/20' },
          { label: t('admin.teams_section.approved'), value: onboardRequests.filter(r => r.status === 'APPROVED').length, color: 'text-green-400', bg: 'bg-green-500/5 border-green-500/20' },
          { label: t('admin.teams_section.rejected'), value: onboardRequests.filter(r => r.status === 'REJECTED').length, color: 'text-red-400', bg: 'bg-red-500/5 border-red-500/20' },
        ].map(s => (
          <div key={s.label} className={cn("rounded-xl p-4 text-center border", s.bg)}>
            <p className={cn("text-2xl font-black", s.color)}>{s.value}</p>
            <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest mt-1">{s.label}</p>
          </div>
        ))}
      </div>

      {/* Filter Tabs */}
      <div className="flex gap-1 bg-zinc-900 border border-zinc-800 rounded-full p-1 w-fit">
        {['ALL', 'APPLIED', 'APPROVED', 'REJECTED'].map(f => {
          const filterLabel =
            f === 'ALL' ? t('admin.teams_section.filter_all')
            : f === 'APPLIED' ? t('admin.teams_section.filter_pending')
            : f === 'APPROVED' ? t('admin.teams_section.filter_approved')
            : t('admin.teams_section.filter_rejected');
          return (
            <button key={f} onClick={() => setOnboardFilter(f)} className={cn("px-4 py-1.5 text-[9px] font-bold uppercase rounded-full transition-all", onboardFilter === f ? 'bg-yellow-500 text-black' : 'text-zinc-500 hover:text-white')}>{filterLabel}</button>
          );
        })}
      </div>

      {filteredOnboard.length === 0 ? (
        <div className="p-16 text-center border border-zinc-800 border-dashed rounded-3xl bg-zinc-900/30">
          <div className="w-16 h-16 bg-zinc-800/50 rounded-2xl flex items-center justify-center mx-auto mb-4">
            <ClipboardCheck className="w-8 h-8 text-zinc-700" />
          </div>
          <h4 className="text-white font-bold text-sm mb-1">{t('admin.teams_section.no_requests')}</h4>
          <p className="text-zinc-500 text-xs max-w-sm mx-auto">
            {onboardFilter !== 'ALL'
              ? t('admin.teams_section.no_requests_with_status').replace('{status}', onboardFilter === 'APPLIED' ? t('admin.teams_section.filter_pending') : onboardFilter === 'APPROVED' ? t('admin.teams_section.filter_approved') : t('admin.teams_section.filter_rejected'))
              : t('admin.teams_section.no_requests_all')}
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
          {filteredOnboard.map((req: OnboardRequest) => {
            const createdDate = req.createdAt ? new Date(req.createdAt).toLocaleDateString('en-CA', { month: 'short', day: 'numeric', year: 'numeric' }) : null;
            const statusColors = approvalStatusClasses(req.status);

            return (
              <div key={req.id} className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-6 hover:border-zinc-600 transition-all">
                {/* Header */}
                <div className="flex justify-between items-start mb-4">
                  <div className="min-w-0">
                    <h4 className="text-lg font-black text-white italic uppercase tracking-tighter truncate">{req.teamName}</h4>
                    <div className="flex items-center gap-2 mt-1 flex-wrap">
                      {req.type && (
                        <span className="px-2 py-0.5 bg-blue-500/10 text-blue-400 rounded-lg text-[9px] font-black uppercase tracking-wider border border-blue-500/20">
                          {req.type}
                        </span>
                      )}
                      {req.division && (
                        <span className="px-2 py-0.5 bg-zinc-700/50 text-zinc-400 rounded-lg text-[9px] font-bold uppercase">
                          {req.division}
                        </span>
                      )}
                      {createdDate && (
                        <span className="text-[9px] text-zinc-600">{createdDate}</span>
                      )}
                    </div>
                  </div>
                  <span className={cn("px-2.5 py-1 text-[9px] font-black uppercase rounded-full border shrink-0", statusColors)}>
                    {req.status === 'APPLIED' ? t('admin.teams_section.status_pending') : req.status}
                  </span>
                </div>

                {/* Details */}
                <div className="space-y-3">
                  {/* Location */}
                  {(req.city || req.provinceState) && (
                    <div className="flex items-center gap-2 text-xs text-zinc-400">
                      <MapPin className="w-3.5 h-3.5 text-zinc-600 shrink-0" />
                      <span>{req.city}{req.city && req.provinceState ? ', ' : ''}{req.provinceState}</span>
                    </div>
                  )}

                  {/* Coach Contact Card */}
                  <div className="bg-zinc-900/50 p-4 rounded-xl border border-zinc-800/50 space-y-2">
                    <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest flex items-center gap-1">
                      <Shield className="w-3 h-3" /> {t('admin.teams_section.head_coach')}
                    </p>
                    <p className="text-sm text-white font-bold">{req.coachFirstName} {req.coachLastName}</p>
                    <div className="flex items-center gap-2 text-xs">
                      <Mail className="w-3 h-3 text-zinc-600 shrink-0" />
                      <span className="text-zinc-400">{req.coachEmail}</span>
                    </div>
                    {req.coachPhone && (
                      <div className="flex items-center gap-2 text-xs">
                        <span className="text-zinc-600">📱</span>
                        <span className="text-zinc-400">{req.coachPhone}</span>
                      </div>
                    )}
                  </div>

                  {/* Notes */}
                  {req.notes && (
                    <div className="bg-zinc-900/30 px-3 py-2 rounded-lg">
                      <p className="text-[9px] text-zinc-500 uppercase font-bold mb-1">{t('admin.teams_section.notes')}</p>
                      <p className="text-xs text-zinc-400">{req.notes}</p>
                    </div>
                  )}

                  {/* Admin rejection notes */}
                  {req.adminNotes && req.status === 'REJECTED' && (
                    <div className="bg-red-500/5 border border-red-500/10 px-3 py-2 rounded-lg">
                      <p className="text-[9px] text-red-400/60 uppercase font-bold mb-1">{t('admin.teams_section.rejection_reason')}</p>
                      <p className="text-xs text-red-400/80">{req.adminNotes}</p>
                    </div>
                  )}
                </div>

                {/* Actions */}
                {req.status === 'APPLIED' && (
                  <div className="flex gap-2 pt-4 mt-4 border-t border-zinc-800/50">
                    <button
                      onClick={() => approveOnboarding(req.id)}
                      className="flex items-center gap-1.5 px-4 py-2.5 bg-green-500/10 text-green-400 text-xs font-bold uppercase rounded-xl border border-green-500/20 hover:bg-green-500/20 transition-all"
                    >
                      <CheckCircle className="w-3.5 h-3.5" /> {t('admin.teams_section.approve_provision')}
                    </button>
                    <button
                      onClick={() => rejectOnboarding(req.id)}
                      className="flex items-center gap-1.5 px-4 py-2.5 bg-red-500/10 text-red-400 text-xs font-bold uppercase rounded-xl border border-red-500/20 hover:bg-red-500/20 transition-all"
                    >
                      <XCircle className="w-3.5 h-3.5" /> {t('admin.teams_section.reject')}
                    </button>
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
