import React from 'react';
import { CheckCircle2, XCircle } from 'lucide-react';
import type { AdminUser, AdminPlayer } from '../../../types';
import { timeAgo } from '../../../lib/timeAgo';
import { formatRole } from '../../../lib/utils';
import { playerAvatar, userAvatar } from '../../../lib/avatar';
import { PersonAvatar } from './PersonAvatar';
import { renderPresence } from './presence';
import type { PeopleColumn } from './PeopleTable';
import type { PeopleSegment } from './segments';

/**
 * Per-segment column configs for the People hub table.
 *
 * The renderers rely on shared state (linked-user lookup, list of users)
 * that lives in PeopleHub, so column factories take a context object rather
 * than owning that state themselves.
 */

export interface UserColumnContext {
  t: (k: string) => string;
  playersByUserId: Map<number, AdminPlayer>;
}

export interface PlayerColumnContext {
  t: (k: string) => string;
  users: AdminUser[];
}

export function getUserColumns(ctx: UserColumnContext): PeopleColumn<AdminUser>[] {
  const { t, playersByUserId } = ctx;
  return [
    {
      key: 'name',
      header: t('admin.people.col.name'),
      render: u => {
        const linkedPlayer = playersByUserId.get(u.id);
        const src = userAvatar(u, linkedPlayer);
        const tone = u.role === 'PLAYER' ? 'player' : 'neutral';
        return (
          <div className="flex items-center gap-2.5">
            <PersonAvatar src={src} name={`${u.firstName ?? ''} ${u.lastName ?? ''}`.trim()} tone={tone} />
            <div className="min-w-0">
              <div className="text-sm font-bold text-white truncate">{u.firstName} {u.lastName}</div>
              <div className="text-[11px] text-zinc-500 truncate">{u.email}</div>
            </div>
          </div>
        );
      },
    },
    {
      key: 'role',
      header: t('admin.people.col.role'),
      render: u => <span className="text-xs text-zinc-300 font-semibold">{formatRole(u.role)}</span>,
    },
    {
      key: 'status',
      header: t('admin.people.col.status'),
      render: u => {
        // Show presence (online / "2h ago") for players and coaches; keep
        // account status (active / suspended) for admin/staff/team-manager.
        if (u.role === 'PLAYER' || u.role === 'COACH') {
          return renderPresence(u.lastActiveAt, t);
        }
        return (
          <span className="flex items-center gap-1.5">
            <span className={`w-2 h-2 rounded-full ${u.isActive !== false ? 'bg-green-400' : 'bg-red-400'}`} />
            <span className={`text-xs font-bold ${u.isActive !== false ? 'text-green-400' : 'text-red-400'}`}>
              {u.isActive !== false ? t('admin.users.active') : t('admin.users.suspended')}
            </span>
          </span>
        );
      },
    },
    {
      key: 'joined',
      header: t('admin.people.col.joined'),
      render: u => <span className="text-xs text-zinc-400">{u.createdAt ? timeAgo(u.createdAt) : '\u2014'}</span>,
    },
  ];
}

export function getPlayerColumns(ctx: PlayerColumnContext): PeopleColumn<AdminPlayer>[] {
  const { t, users } = ctx;
  return [
    {
      key: 'name',
      header: t('admin.people.col.name'),
      render: p => {
        const src = playerAvatar(p);
        const name = `${p.firstName || p.name || ''} ${p.lastName || ''}`.trim();
        return (
          <div className="flex items-center gap-2.5">
            <PersonAvatar src={src} name={name} tone="player" />
            <div className="min-w-0">
              <div className="text-sm font-bold text-white truncate">{p.firstName || p.name} {p.lastName || ''}</div>
              <div className="text-[11px] text-zinc-500 truncate">{p.email || ''}</div>
            </div>
          </div>
        );
      },
    },
    {
      key: 'presence',
      header: t('admin.people.col.status'),
      render: p => {
        const linked = p.linkedUserId ? Number(p.linkedUserId) : NaN;
        const linkedUser = !Number.isNaN(linked) ? users.find(u => u.id === linked) : undefined;
        return renderPresence(linkedUser?.lastActiveAt, t);
      },
    },
    {
      key: 'position',
      header: t('admin.people.col.position'),
      render: p => <span className="text-xs font-semibold text-zinc-300">{p.position || '\u2014'}</span>,
    },
    {
      key: 'number',
      header: t('admin.people.col.number'),
      align: 'center',
      render: p => <span className="text-xs font-bold text-yellow-500">{p.number ?? '\u2014'}</span>,
    },
    {
      key: 'team',
      header: t('admin.people.col.team'),
      render: p => <span className="text-xs text-zinc-300">{p.team?.name || p.teamName || '\u2014'}</span>,
    },
    {
      key: 'verified',
      header: t('admin.people.col.verified'),
      align: 'center',
      render: p => p.isVerified
        ? <CheckCircle2 className="inline w-4 h-4 text-green-400" aria-label={t('common.verified')} />
        : <XCircle className="inline w-4 h-4 text-zinc-600" aria-label={t('common.unverified')} />,
    },
  ];
}

export type ColumnsForSegment =
  | { kind: 'user'; columns: PeopleColumn<AdminUser>[] }
  | { kind: 'player'; columns: PeopleColumn<AdminPlayer>[] };

/**
 * Return the column config for the active segment. The player segment uses
 * a player-typed column list; every other segment uses the user-typed list.
 */
export function getColumnsForSegment(
  segment: PeopleSegment,
  userCtx: UserColumnContext,
  playerCtx: PlayerColumnContext,
): ColumnsForSegment {
  if (segment === 'players') {
    return { kind: 'player', columns: getPlayerColumns(playerCtx) };
  }
  return { kind: 'user', columns: getUserColumns(userCtx) };
}
