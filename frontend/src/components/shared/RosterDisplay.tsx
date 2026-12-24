import { isPresent } from '../../lib/utils';
import { useState, useMemo } from 'react';
import { useLanguage } from '../../lib/LanguageContext';

export interface RosterEntry {
  scoutingSlug: string | null;
  firstName: string | null;
  lastName: string | null;
  position: string | null;
  number: number | null;
  photoUrl: string | null;
  verified: boolean;
}

export type SortBy = 'position' | 'name' | 'jerseyNumber';

interface RosterDisplayProps {
  roster: RosterEntry[];
  sortBy?: SortBy;
  filterPosition?: string;
}

function VerifiedBadge({ label }: { label: string }) {
  return (
    <span
      aria-label={label}
      title={label}
      className="inline-flex items-center justify-center w-4 h-4 rounded-full bg-yellow-500/20 text-yellow-400"
    >
      <svg
        xmlns="http://www.w3.org/2000/svg"
        viewBox="0 0 20 20"
        fill="currentColor"
        aria-hidden="true"
        className="w-3 h-3"
      >
        <path
          fillRule="evenodd"
          d="M16.403 12.652a3 3 0 000-5.304 3 3 0 00-3.75-3.751 3 3 0 00-5.305 0 3 3 0 00-3.751 3.75 3 3 0 000 5.305 3 3 0 003.75 3.751 3 3 0 005.305 0 3 3 0 003.751-3.75zm-2.546-4.46a.75.75 0 00-1.214-.883l-3.483 4.79-1.88-1.88a.75.75 0 10-1.06 1.061l2.5 2.5a.75.75 0 001.137-.089l4-5.5z"
          clipRule="evenodd"
        />
      </svg>
    </span>
  );
}

function PlayerAvatar({
  photoUrl,
  name,
}: {
  photoUrl: string | null;
  name: string;
}) {
  if (photoUrl) {
    return (
      <img
        src={photoUrl}
        alt=""
        className="w-10 h-10 rounded-full object-cover border border-zinc-800 shrink-0"
      />
    );
  }
  return (
    <div
      aria-hidden="true"
      className="w-10 h-10 rounded-full bg-zinc-800 shrink-0 flex items-center justify-center text-zinc-600 text-xs font-bold select-none"
    >
      {name.charAt(0).toUpperCase()}
    </div>
  );
}

function sortEntries(entries: RosterEntry[], sortBy: SortBy): RosterEntry[] {
  const collator = new Intl.Collator(undefined, { sensitivity: 'base' });
  return [...entries].sort((a, b) => {
    if (sortBy === 'jerseyNumber') {
      const na = a.number ?? Infinity;
      const nb = b.number ?? Infinity;
      return na - nb;
    }
    if (sortBy === 'position') {
      const pa = a.position ?? '';
      const pb = b.position ?? '';
      const cmp = collator.compare(pa, pb);
      if (cmp !== 0) return cmp;
      // Secondary: last name
      return collator.compare(a.lastName ?? '', b.lastName ?? '');
    }
    // name
    const lastCmp = collator.compare(a.lastName ?? '', b.lastName ?? '');
    if (lastCmp !== 0) return lastCmp;
    return collator.compare(a.firstName ?? '', b.firstName ?? '');
  });
}

export function RosterDisplay({
  roster,
  sortBy: initialSortBy = 'position',
  filterPosition: initialFilterPosition,
}: RosterDisplayProps) {
  const { t } = useLanguage();
  const [sortBy, setSortBy] = useState<SortBy>(initialSortBy);
  const [filterPosition, setFilterPosition] = useState<string>(
    initialFilterPosition ?? '',
  );

  const positions = useMemo(() => {
    const seen = new Set<string>();
    for (const entry of roster) {
      if (entry.position) seen.add(entry.position);
    }
    return Array.from(seen).sort();
  }, [roster]);

  const displayed = useMemo(() => {
    const filtered =
      filterPosition
        ? roster.filter(
            (r) =>
              r.position?.toLowerCase() === filterPosition.toLowerCase(),
          )
        : roster;
    return sortEntries(filtered, sortBy);
  }, [roster, filterPosition, sortBy]);

  const SORT_OPTIONS: { value: SortBy; label: string }[] = [
    { value: 'position', label: t('public.roster.sort.position') },
    { value: 'name', label: t('public.roster.sort.name') },
    { value: 'jerseyNumber', label: t('public.roster.sort.number') },
  ];

  const privacyLabel = t('public.player.privacy.hidden');
  const verifiedLabel = t('public.roster.verified_badge');

  function displayName(entry: RosterEntry): string {
    const parts = [entry.firstName, entry.lastName].filter(Boolean);
    return parts.length > 0 ? parts.join(' ') : privacyLabel;
  }

  return (
    <div className="space-y-4">
      {/* Controls */}
      <div className="flex flex-wrap items-center gap-3">
        {/* Sort toggle */}
        <div className="flex items-center gap-2">
          <span className="text-xs text-zinc-500 uppercase tracking-wider">
            {t('public.roster.sort_label')}
          </span>
          <div className="flex gap-1">
            {SORT_OPTIONS.map((opt) => (
              <button
                key={opt.value}
                type="button"
                onClick={() => setSortBy(opt.value)}
                className={`min-h-[36px] px-3 py-1.5 rounded-lg text-xs font-bold uppercase tracking-wider transition ${
                  sortBy === opt.value
                    ? 'bg-yellow-500 text-black'
                    : 'bg-zinc-800/60 text-zinc-300 hover:bg-zinc-700/60'
                }`}
              >
                {opt.label}
              </button>
            ))}
          </div>
        </div>

        {/* Position filter */}
        {positions.length > 0 && (
          <div className="flex items-center gap-2 ml-auto">
            <label
              htmlFor="roster-position-filter"
              className="text-xs text-zinc-500 uppercase tracking-wider"
            >
              {t('public.roster.filter_label')}
            </label>
            <select
              id="roster-position-filter"
              value={filterPosition}
              onChange={(e) => setFilterPosition(e.target.value)}
              className="bg-zinc-800/60 border border-zinc-700/50 text-zinc-200 text-xs rounded-lg px-2 py-1.5 min-h-[36px] focus:outline-none focus:ring-1 focus:ring-yellow-500/50"
            >
              <option value="">{t('public.roster.filter.all_positions')}</option>
              {positions.map((pos) => (
                <option key={pos} value={pos}>
                  {pos}
                </option>
              ))}
            </select>
          </div>
        )}
      </div>

      {/* Empty states */}
      {displayed.length === 0 && roster.length === 0 && (
        <div className="py-10 text-center text-sm text-zinc-500">
          {t('public.roster.empty_no_players')}
        </div>
      )}
      {displayed.length === 0 && roster.length > 0 && (
        <div className="py-10 text-center text-sm text-zinc-500">
          {t('public.roster.empty_no_match')}
        </div>
      )}

      {displayed.length > 0 && (
        <>
          {/* Desktop table (lg+) */}
          <div className="hidden lg:block overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="text-zinc-500 text-xs uppercase tracking-wider border-b border-zinc-800">
                  <th className="py-2 pr-4 text-left w-10">
                    {t('public.roster.col.photo')}
                  </th>
                  <th className="py-2 pr-4 text-left">
                    {t('public.roster.col.name')}
                  </th>
                  <th className="py-2 pr-4 text-left">
                    <span className="font-black uppercase italic tracking-tighter">
                      {t('public.roster.col.position')}
                    </span>
                  </th>
                  <th className="py-2 pr-4 text-center w-16">
                    {t('public.roster.col.number')}
                  </th>
                  <th className="py-2 text-center w-16">
                    {t('public.roster.col.verified')}
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-zinc-800/60">
                {displayed.map((entry, i) => {
                  const name = displayName(entry);
                  const rowKey = entry.scoutingSlug ?? `${name}-${i}`;
                  const isLinked = Boolean(entry.scoutingSlug);
                  return (
                    <tr
                      key={rowKey}
                      className={
                        isLinked
                          ? 'hover:bg-zinc-800/30 transition cursor-pointer'
                          : ''
                      }
                      onClick={
                        isLinked
                          ? () => {
                              window.location.href = `/players/${entry.scoutingSlug}`;
                            }
                          : undefined
                      }
                    >
                      <td className="py-3 pr-4">
                        <PlayerAvatar photoUrl={entry.photoUrl} name={name} />
                      </td>
                      <td className="py-3 pr-4">
                        {isLinked ? (
                          <a
                            href={`/players/${entry.scoutingSlug}`}
                            className="text-white font-bold hover:text-yellow-400 transition"
                            onClick={(e) => e.stopPropagation()}
                          >
                            {name}
                          </a>
                        ) : (
                          <span className="text-white font-bold">{name}</span>
                        )}
                      </td>
                      <td className="py-3 pr-4">
                        {entry.position ? (
                          <span className="font-black uppercase italic tracking-tighter text-zinc-300 text-xs">
                            {entry.position}
                          </span>
                        ) : (
                          <span className="text-zinc-600">—</span>
                        )}
                      </td>
                      <td className="py-3 pr-4 text-center text-zinc-300 font-bold">
                        {isPresent(entry.number) ? `#${entry.number}` : '–'}
                      </td>
                      <td className="py-3 text-center">
                        {entry.verified && (
                          <VerifiedBadge label={verifiedLabel} />
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          {/* Mobile/tablet card grid (phones: 1 col, tablets: 2 col) */}
          <ul className="lg:hidden grid grid-cols-1 sm:grid-cols-2 gap-3">
            {displayed.map((entry, i) => {
              const name = displayName(entry);
              const cardInner = (
                <div className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-xl p-3 flex items-center gap-3 hover:bg-zinc-800/40 transition">
                  <PlayerAvatar photoUrl={entry.photoUrl} name={name} />
                  <div className="min-w-0 flex-1">
                    <div className="flex items-center gap-1.5">
                      <span className="text-white font-bold truncate text-sm">
                        {name}
                      </span>
                      {entry.verified && (
                        <VerifiedBadge label={verifiedLabel} />
                      )}
                    </div>
                    {entry.position && (
                      <div className="font-black uppercase italic tracking-tighter text-zinc-400 text-xs mt-0.5">
                        {entry.position}
                      </div>
                    )}
                  </div>
                  {isPresent(entry.number) && (
                    <div className="shrink-0 text-zinc-400 font-bold text-sm tabular-nums">
                      #{entry.number}
                    </div>
                  )}
                </div>
              );

              if (entry.scoutingSlug) {
                return (
                  <li key={entry.scoutingSlug ?? `${name}-${i}`}>
                    <a
                      href={`/players/${entry.scoutingSlug}`}
                      className="block"
                      aria-label={name}
                    >
                      {cardInner}
                    </a>
                  </li>
                );
              }
              return (
                <li key={`${name}-${i}`}>
                  {cardInner}
                </li>
              );
            })}
          </ul>
        </>
      )}
    </div>
  );
}
