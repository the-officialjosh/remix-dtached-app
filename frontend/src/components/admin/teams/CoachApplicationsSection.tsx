import React from 'react';
import { motion, AnimatePresence } from 'motion/react';
import {
  CheckCircle, XCircle, Shield, MapPin, Mail, Trophy,
  ChevronDown, Archive, RefreshCw,
} from 'lucide-react';
import { cn, approvalStatusClasses } from '../../../lib/utils';
import { useLanguage } from '../../../lib/LanguageContext';
import type { CoachApplication } from '../../../types';

interface CoachApplicationsSectionProps {
  coachApps: CoachApplication[];
  filteredApps: CoachApplication[];
  appFilter: string;
  setAppFilter: (f: string) => void;
  expandedAppId: number | null;
  setExpandedAppId: (id: number | null) => void;
  rejectingId: number | null;
  setRejectingId: (id: number | null) => void;
  rejectNotes: string;
  setRejectNotes: (n: string) => void;
  approveAndProvision: (id: number) => void;
  rejectApplication: (id: number) => void;
  archiveApplication: (id: number) => void;
  reconsiderApplication: (id: number) => void;
}

export default function CoachApplicationsSection({
  coachApps, filteredApps, appFilter, setAppFilter,
  expandedAppId, setExpandedAppId,
  rejectingId, setRejectingId, rejectNotes, setRejectNotes,
  approveAndProvision, rejectApplication,
  archiveApplication, reconsiderApplication,
}: CoachApplicationsSectionProps) {
  const { t } = useLanguage();
  return (
    <div className="space-y-6">
      {/* Summary Stats */}
      <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
        {[
          { label: t('admin.teams_section.total'), value: coachApps.length, color: 'text-white', bg: 'bg-zinc-800/50 border-zinc-700' },
          { label: t('admin.teams_section.pending'), value: coachApps.filter(a => a.status === 'APPLIED').length, color: 'text-yellow-500', bg: 'bg-yellow-500/5 border-yellow-500/20' },
          { label: t('admin.teams_section.approved'), value: coachApps.filter(a => a.status === 'APPROVED').length, color: 'text-green-400', bg: 'bg-green-500/5 border-green-500/20' },
          { label: t('admin.teams_section.rejected'), value: coachApps.filter(a => a.status === 'REJECTED').length, color: 'text-red-400', bg: 'bg-red-500/5 border-red-500/20' },
        ].map(s => (
          <div key={s.label} className={cn("rounded-xl p-4 text-center border", s.bg)}>
            <p className={cn("text-2xl font-black", s.color)}>{s.value}</p>
            <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest mt-1">{s.label}</p>
          </div>
        ))}
      </div>

      {/* Filter Tabs */}
      <div className="flex gap-1 bg-zinc-900 border border-zinc-800 rounded-full p-1 w-fit">
        {['ALL', 'APPLIED', 'APPROVED', 'REJECTED', 'ARCHIVED'].map(f => {
          const filterLabel =
            f === 'ALL' ? t('admin.teams_section.filter_all')
            : f === 'APPLIED' ? t('admin.teams_section.filter_pending')
            : f === 'APPROVED' ? t('admin.teams_section.filter_approved')
            : f === 'REJECTED' ? t('admin.teams_section.filter_rejected')
            : t('admin.teams_section.filter_archived');
          return (
            <button key={f} onClick={() => setAppFilter(f)} className={cn("px-4 py-1.5 text-[9px] font-bold uppercase rounded-full transition-all", appFilter === f ? 'bg-yellow-500 text-black' : 'text-zinc-500 hover:text-white')}>{filterLabel}</button>
          );
        })}
      </div>

      {filteredApps.length === 0 ? (
        <div className="p-16 text-center border border-zinc-800 border-dashed rounded-3xl bg-zinc-900/30">
          <div className="w-16 h-16 bg-zinc-800/50 rounded-2xl flex items-center justify-center mx-auto mb-4">
            <Shield className="w-8 h-8 text-zinc-700" />
          </div>
          <h4 className="text-white font-bold text-sm mb-1">{t('admin.teams_section.no_applications')}</h4>
          <p className="text-zinc-500 text-xs max-w-sm mx-auto">
            {appFilter === 'ALL'
              ? t('admin.teams_section.no_applications_all')
              : t('admin.teams_section.no_applications_with_status').replace('{status}', appFilter === 'APPLIED' ? t('admin.teams_section.pending') : appFilter.toLowerCase())}
          </p>
        </div>
      ) : (
        <div className="space-y-2">
          {filteredApps.map((app: CoachApplication) => {
            const createdDate = app.createdAt ? new Date(app.createdAt).toLocaleDateString('en-CA', { month: 'short', day: 'numeric', year: 'numeric' }) : null;
            const statusColors = approvalStatusClasses(app.status);

            const isExpanded = expandedAppId === app.id;

            // Parse structured notes
            const isTeamInterest = app.notes?.startsWith('[TEAM INTEREST SUBMISSION]');
            const parsedFields: { label: string; value: string }[] = [];
            let achievementsBlock = '';
            let strengthsBlock = '';
            let gameFilmBlock = '';

            if (isTeamInterest && app.notes) {
              const lines = app.notes.split('\n');
              let section = '';
              for (const line of lines) {
                if (line.startsWith('[TEAM INTEREST SUBMISSION]')) continue;
                if (line.startsWith('Program: ')) parsedFields.push({ label: t('admin.teams_section.parsed_program'), value: line.replace('Program: ', '') });
                else if (line.startsWith('Division: ')) parsedFields.push({ label: t('admin.teams_section.parsed_division'), value: line.replace('Division: ', '') });
                else if (line.startsWith('Event Interest: ')) parsedFields.push({ label: t('admin.teams_section.parsed_event'), value: line.replace('Event Interest: ', '') });
                else if (line.startsWith('Achievements:')) section = 'achievements';
                else if (line.startsWith('Strengths & Notable Players:')) section = 'strengths';
                else if (line.startsWith('Game Film / Highlights:')) section = 'film';
                else if (line.trim()) {
                  if (section === 'achievements') achievementsBlock += (achievementsBlock ? '\n' : '') + line;
                  else if (section === 'strengths') strengthsBlock += (strengthsBlock ? '\n' : '') + line;
                  else if (section === 'film') gameFilmBlock += (gameFilmBlock ? '\n' : '') + line;
                }
              }
            }

            return (
              <div key={app.id} className={cn("border rounded-2xl transition-all duration-200", isExpanded ? 'bg-zinc-800/50 border-zinc-600 shadow-lg shadow-black/10' : 'bg-zinc-800/30 border-zinc-800 hover:border-zinc-700')}>
                {/* Accordion Header */}
                <button
                  onClick={() => setExpandedAppId(isExpanded ? null : app.id)}
                  className="w-full flex items-center justify-between px-5 py-4 text-left"
                >
                  <div className="flex items-center gap-3 min-w-0">
                    <div className="w-8 h-8 rounded-full bg-zinc-700 flex items-center justify-center shrink-0">
                      <span className="text-[10px] font-black text-yellow-500">
                        {(app.fullName || app.firstName || '?')[0].toUpperCase()}
                      </span>
                    </div>
                    <div className="min-w-0">
                      <p className="text-sm font-bold text-white truncate">
                        {app.fullName || `${app.firstName || ''} ${app.lastName || ''}`.trim() || t('admin.teams_section.unknown')}
                      </p>
                      <p className="text-[10px] text-zinc-500 truncate">
                        {app.email}{app.teamName && !app.teamName.startsWith('[Contact:') ? ` · ${app.teamName}` : ''}{app.city ? ` · ${app.city}` : ''}
                      </p>
                    </div>
                  </div>
                  <div className="flex items-center gap-3 shrink-0">
                    {createdDate && <span className="text-[9px] text-zinc-600 hidden md:block">{createdDate}</span>}
                    <span className={cn("px-2 py-0.5 text-[9px] font-black uppercase rounded-full border", statusColors)}>
                      {app.status === 'APPLIED' ? t('admin.teams_section.status_pending') : app.status}
                    </span>
                    <motion.div animate={{ rotate: isExpanded ? 180 : 0 }} transition={{ duration: 0.2 }}>
                      <ChevronDown className="w-4 h-4 text-zinc-500" />
                    </motion.div>
                  </div>
                </button>

                {/* Accordion Body */}
                <AnimatePresence initial={false}>
                {isExpanded && (
                  <motion.div
                    initial={{ opacity: 0, height: 0 }}
                    animate={{ opacity: 1, height: 'auto' }}
                    exit={{ opacity: 0, height: 0 }}
                    transition={{ duration: 0.25, ease: [0.4, 0, 0.2, 1] }}
                    className="overflow-hidden"
                  >
                  <div className="px-5 pb-5 space-y-4 border-t border-zinc-800">
                    {/* Contact Info */}
                    <div className="bg-zinc-900/50 p-4 rounded-xl border border-zinc-800/50 space-y-2 mt-4">
                      <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest flex items-center gap-1">
                        <Shield className="w-3 h-3" /> {t('admin.teams_section.contact_info')}
                      </p>
                      <div className="flex items-center gap-2 text-xs">
                        <Mail className="w-3 h-3 text-zinc-600 shrink-0" />
                        <span className="text-zinc-400">{app.email}</span>
                      </div>
                      {app.phone && app.phone !== 'No phone' && (
                        <div className="flex items-center gap-2 text-xs">
                          <span className="text-zinc-600">📱</span>
                          <span className="text-zinc-400">{app.phone}</span>
                        </div>
                      )}
                      {(app.city || app.leagueOrOrg) && (
                        <div className="flex items-center gap-3 flex-wrap">
                          {app.city && (
                            <div className="flex items-center gap-1.5 text-xs text-zinc-400">
                              <MapPin className="w-3 h-3 text-zinc-600 shrink-0" />
                              <span>{app.city}</span>
                            </div>
                          )}
                          {app.leagueOrOrg && (
                            <div className="flex items-center gap-1.5 text-xs text-zinc-400">
                              <Trophy className="w-3 h-3 text-zinc-600 shrink-0" />
                              <span>{app.leagueOrOrg}</span>
                            </div>
                          )}
                        </div>
                      )}
                      {app.socialOrWebsite && (
                        <div className="flex items-center gap-2 text-xs">
                          <span className="text-cyan-500 truncate">{app.socialOrWebsite}</span>
                        </div>
                      )}
                    </div>

                    {/* Parsed structured fields (Team Interest) */}
                    {isTeamInterest && parsedFields.length > 0 && (
                      <div className="flex flex-wrap gap-2">
                        {parsedFields.map((f, i) => (
                          <div key={i} className="bg-zinc-900/50 px-3 py-2 rounded-xl border border-zinc-800/50">
                            <p className="text-[8px] text-zinc-600 uppercase font-bold tracking-widest">{f.label}</p>
                            <p className="text-xs text-white font-bold mt-0.5">{f.value || '—'}</p>
                          </div>
                        ))}
                      </div>
                    )}

                    {achievementsBlock && (
                      <div className="bg-zinc-900/30 px-3 py-2 rounded-lg">
                        <p className="text-[9px] text-zinc-500 uppercase font-bold mb-1">🏆 {t('admin.teams_section.achievements_emoji')}</p>
                        <p className="text-xs text-zinc-400 whitespace-pre-wrap">{achievementsBlock}</p>
                      </div>
                    )}
                    {strengthsBlock && (
                      <div className="bg-zinc-900/30 px-3 py-2 rounded-lg">
                        <p className="text-[9px] text-zinc-500 uppercase font-bold mb-1">💪 {t('admin.teams_section.strengths_emoji')}</p>
                        <p className="text-xs text-zinc-400 whitespace-pre-wrap">{strengthsBlock}</p>
                      </div>
                    )}
                    {gameFilmBlock && (
                      <div className="bg-zinc-900/30 px-3 py-2 rounded-lg">
                        <p className="text-[9px] text-zinc-500 uppercase font-bold mb-1">🎬 {t('admin.teams_section.game_film_emoji')}</p>
                        <p className="text-xs text-cyan-500 whitespace-pre-wrap break-all">{gameFilmBlock}</p>
                      </div>
                    )}

                    {/* Fallback: raw notes */}
                    {!isTeamInterest && app.notes && (
                      <div className="bg-zinc-900/30 px-3 py-2 rounded-lg">
                        <p className="text-[9px] text-zinc-500 uppercase font-bold mb-1">{t('admin.teams_section.notes')}</p>
                        <p className="text-xs text-zinc-400 whitespace-pre-wrap">{app.notes}</p>
                      </div>
                    )}

                    {/* Admin rejection notes */}
                    {app.adminNotes && app.status === 'REJECTED' && (
                      <div className="bg-red-500/5 border border-red-500/10 px-3 py-2 rounded-lg">
                        <p className="text-[9px] text-red-400/60 uppercase font-bold mb-1">{t('admin.teams_section.rejection_reason')}</p>
                        <p className="text-xs text-red-400/80">{app.adminNotes}</p>
                      </div>
                    )}

                    {/* Actions */}
                    <div className="flex gap-2 pt-3 border-t border-zinc-800/50 flex-wrap">
                      {/* Approve & Provision — only for APPLIED */}
                      {app.status === 'APPLIED' && (
                        <button
                          onClick={() => approveAndProvision(app.id)}
                          className="flex items-center gap-1.5 px-4 py-2 bg-green-500/10 text-green-400 text-xs font-bold uppercase rounded-xl border border-green-500/20 hover:bg-green-500/20 transition-all"
                        >
                          <CheckCircle className="w-3.5 h-3.5" /> {t('admin.teams_section.approve_provision_team')}
                        </button>
                      )}

                      {/* Reject — for APPLIED, or Revoke — for APPROVED */}
                      {(app.status === 'APPLIED' || app.status === 'APPROVED') && (
                        rejectingId === app.id ? (
                          <div className="flex-1 flex gap-2">
                            <input placeholder={app.status === 'APPROVED' ? t('admin.teams_section.revoke_placeholder') : t('admin.teams_section.reject_placeholder')} value={rejectNotes} onChange={e => setRejectNotes(e.target.value)} className="flex-1 bg-zinc-900 border border-zinc-700 rounded-lg px-3 py-1.5 text-xs text-white" />
                            <button onClick={() => rejectApplication(app.id)} className="px-3 py-1.5 bg-red-500 text-white text-[10px] font-bold uppercase rounded-lg">{t('admin.teams_section.confirm')}</button>
                            <button onClick={() => { setRejectingId(null); setRejectNotes(''); }} className="px-3 py-1.5 text-zinc-500 text-[10px] font-bold uppercase">{t('admin.teams_section.cancel')}</button>
                          </div>
                        ) : (
                          <button
                            onClick={() => setRejectingId(app.id)}
                            className="flex items-center gap-1.5 px-4 py-2 bg-red-500/10 text-red-400 text-xs font-bold uppercase rounded-xl border border-red-500/20 hover:bg-red-500/20 transition-all"
                          >
                            <XCircle className="w-3.5 h-3.5" /> {app.status === 'APPROVED' ? t('admin.teams_section.revoke') : t('admin.teams_section.reject')}
                          </button>
                        )
                      )}

                      {/* Reconsider — for REJECTED or ARCHIVED */}
                      {(app.status === 'REJECTED' || app.status === 'ARCHIVED') && (
                        <button
                          onClick={() => reconsiderApplication(app.id)}
                          className="flex items-center gap-1.5 px-4 py-2 bg-blue-500/10 text-blue-400 text-xs font-bold uppercase rounded-xl border border-blue-500/20 hover:bg-blue-500/20 transition-all"
                        >
                          <RefreshCw className="w-3.5 h-3.5" /> {t('admin.teams_section.reconsider')}
                        </button>
                      )}

                      {/* Archive — for any non-archived */}
                      {app.status !== 'ARCHIVED' && (
                        <button
                          onClick={() => archiveApplication(app.id)}
                          className="flex items-center gap-1.5 px-4 py-2 bg-zinc-700/30 text-zinc-500 text-xs font-bold uppercase rounded-xl border border-zinc-700/30 hover:bg-zinc-700/50 hover:text-zinc-300 transition-all ml-auto"
                        >
                          <Archive className="w-3.5 h-3.5" /> {t('admin.teams_section.archive')}
                        </button>
                      )}
                    </div>
                  </div>
                  </motion.div>
                )}
                </AnimatePresence>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
