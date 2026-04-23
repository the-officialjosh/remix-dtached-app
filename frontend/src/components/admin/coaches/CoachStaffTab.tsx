import { RefreshCw, Copy, UserCog, ArrowRightLeft } from 'lucide-react';
import { formatStaffRole } from '../../../lib/utils';
import { useLanguage } from '../../../lib/LanguageContext';
import type { TeamStaffMember } from '../../../types';

export interface CoachStaffTabProps {
  staffList: TeamStaffMember[];
  staffLoading: boolean;
  teamTag: string;
  copied: boolean;
  currentUserId: number | undefined;
  onRefresh: () => void;
  onCopyTag: () => void;
  onChangeRole: (staffId: number, newRole: string) => void;
  onRemove: (staffId: number) => void;
  onTransferLeadership: (staffId: number) => void;
}

export function CoachStaffTab({
  staffList,
  staffLoading,
  teamTag,
  copied,
  currentUserId,
  onRefresh,
  onCopyTag,
  onChangeRole,
  onRemove,
  onTransferLeadership,
}: CoachStaffTabProps) {
  const { t } = useLanguage();

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <h3 className="text-lg font-black text-white uppercase italic tracking-tighter">{t('admin.coach_view.team_staff')}</h3>
        <button onClick={onRefresh} className="flex items-center gap-1 px-3 py-1.5 bg-zinc-800 text-zinc-400 text-[10px] font-bold uppercase rounded-lg hover:bg-zinc-700">
          <RefreshCw className="w-3 h-3" /> {t('admin.coach_view.refresh')}
        </button>
      </div>

      {/* Team Tag info */}
      {teamTag && (
        <div className="bg-zinc-800/50 border border-zinc-700 rounded-2xl p-5">
          <p className="text-[10px] text-zinc-500 uppercase font-bold mb-2">{t('admin.coach_view.team_admin_tag')}</p>
          <div className="flex items-center gap-4">
            <p className="text-2xl font-black font-mono text-yellow-500 tracking-widest">{teamTag}</p>
            <button
              onClick={onCopyTag}
              className="px-3 py-1.5 bg-zinc-700 text-white text-[10px] font-bold uppercase rounded-lg hover:bg-zinc-600 flex items-center gap-1"
            >
              <Copy className="w-3 h-3" /> {copied ? t('admin.coach_view.copied') : t('admin.coach_view.copy')}
            </button>
          </div>
          <p className="text-[10px] text-zinc-600 mt-2">{t('admin.coach_view.share_tag_hint')}</p>
        </div>
      )}

      {staffLoading ? (
        <div className="flex justify-center py-12"><div className="w-6 h-6 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" /></div>
      ) : staffList.length === 0 ? (
        <div className="text-center py-12"><UserCog className="w-12 h-12 text-zinc-700 mx-auto mb-3" /><p className="text-zinc-500 text-sm">{t('admin.coach_view.no_staff')}</p></div>
      ) : (
        <div className="space-y-3">
          {staffList.map((s: TeamStaffMember) => {
            const isMe = s.userId === currentUserId;
            const roleLabel = formatStaffRole(s.role);
            const roleColor = s.role === 'HEAD_COACH' ? 'text-yellow-500' : s.role === 'ASSISTANT_COACH' ? 'text-blue-400' : 'text-zinc-400';
            return (
              <div key={s.id} className="bg-zinc-800/50 border border-zinc-800 rounded-2xl p-4 flex items-center justify-between">
                <div className="flex items-center gap-3">
                  <div className="w-10 h-10 rounded-full bg-zinc-700 flex items-center justify-center text-sm font-bold text-white uppercase">
                    {(s.firstName?.[0] || '') + (s.lastName?.[0] || '')}
                  </div>
                  <div>
                    <p className="text-white font-bold text-sm">{s.firstName} {s.lastName} {isMe && <span className="text-[9px] text-zinc-500">(you)</span>}</p>
                    <p className="text-[10px] text-zinc-500">{s.email}</p>
                  </div>
                </div>
                <div className="flex items-center gap-3">
                  <span className={`px-2 py-0.5 text-[9px] font-black uppercase rounded-full border border-zinc-700 ${roleColor}`}>{roleLabel}</span>
                  {!isMe && (
                    <div className="flex gap-1">
                      <select
                        value={s.role}
                        onChange={e => onChangeRole(s.id, e.target.value)}
                        className="bg-zinc-900 border border-zinc-700 rounded-lg text-[10px] text-white px-2 py-1"
                      >
                        <option value="HEAD_COACH">{t('role.head_coach')}</option>
                        <option value="ASSISTANT_COACH">{t('role.assistant_coach')}</option>
                        <option value="TEAM_MANAGER">{t('role.team_manager')}</option>
                      </select>
                      <button onClick={() => onRemove(s.id)} className="px-2 py-1 bg-red-500/10 text-red-400 text-[9px] font-bold uppercase rounded-lg hover:bg-red-500/20">{t('admin.coach_view.remove')}</button>
                      <button onClick={() => onTransferLeadership(s.id)} className="px-2 py-1 bg-yellow-500/10 text-yellow-500 text-[9px] font-bold uppercase rounded-lg hover:bg-yellow-500/20" title={t('admin.coach_view.transfer_hc_title')}>
                        <ArrowRightLeft className="w-3 h-3" />
                      </button>
                    </div>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
