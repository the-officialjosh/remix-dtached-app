import { isPresent } from '../../lib/utils';
import { useLanguage } from '../../lib/LanguageContext';

// ── Types ─────────────────────────────────────────────────────────────────────

export interface PlayerCardTeam {
  id: number;
  slug: string | null;
  name: string | null;
  logoUrl: string | null;
}

export interface PlayerPublicDTO {
  id: number;
  scoutingSlug: string | null;
  firstName: string | null;
  lastName: string | null;
  position: string | null;
  teamPosition: string | null;
  number: number | null;
  photoUrl: string | null;
  verified: boolean | null;
  team: PlayerCardTeam | null;
}

export type PlayerCardVariant = 'full' | 'compact';

export interface PlayerCardProps {
  playerPublicDTO: PlayerPublicDTO;
  variant: PlayerCardVariant;
  /** When true clicking the card navigates to /players/{scoutingSlug} */
  interactive?: boolean;
}

// ── Subcomponents ─────────────────────────────────────────────────────────────

function VerifiedBadge({ label }: { label: string }) {
  return (
    <span
      aria-label={label}
      title={label}
      className="inline-flex items-center justify-center w-6 h-6 rounded-full bg-yellow-500/20 text-yellow-400 shrink-0"
    >
      {/* Checkmark-badge icon */}
      <svg
        xmlns="http://www.w3.org/2000/svg"
        viewBox="0 0 20 20"
        fill="currentColor"
        aria-hidden="true"
        className="w-4 h-4"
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

function InitialsAvatar({
  firstName,
  lastName,
  sizeClass,
}: {
  firstName: string | null;
  lastName: string | null;
  sizeClass: string;
}) {
  const initials =
    [firstName, lastName]
      .filter(Boolean)
      .map((n) => n!.charAt(0).toUpperCase())
      .join('') || '?';

  return (
    <div
      aria-hidden="true"
      className={`${sizeClass} rounded-2xl bg-zinc-800 shrink-0 flex items-center justify-center text-zinc-400 font-black uppercase italic tracking-tighter select-none`}
    >
      {initials}
    </div>
  );
}

// ── Full variant ───────────────────────────────────────────────────────────────

function FullCard({
  playerPublicDTO,
  interactive,
}: {
  playerPublicDTO: PlayerPublicDTO;
  interactive: boolean;
}) {
  const { t } = useLanguage();
  const {
    firstName,
    lastName,
    position,
    teamPosition,
    number,
    photoUrl,
    verified,
    team,
    scoutingSlug,
  } = playerPublicDTO;

  const displayName =
    [firstName, lastName].filter(Boolean).join(' ') ||
    t('public.player.privacy.hidden');

  const teamLabel = team?.name ?? t('public.playerCard.unaffiliated');
  const verifiedLabel = t('public.playerCard.verified');
  const numberLabel = isPresent(number) ? `#${number}` : null;

  const cardContent = (
    <div className="relative bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 lg:p-8 flex flex-col lg:flex-row items-start lg:items-center gap-4 lg:gap-8 shadow-xl shadow-black/40">
      {/* Verified badge — top-right corner */}
      {verified && (
        <div className="absolute top-4 right-4">
          <VerifiedBadge label={verifiedLabel} />
        </div>
      )}

      {/* Photo / avatar */}
      {photoUrl ? (
        <img
          src={photoUrl}
          alt={t('public.playerCard.fallbackAlt')}
          className="w-40 h-40 lg:w-48 lg:h-48 rounded-2xl object-cover border border-zinc-800 shrink-0 shadow-lg shadow-black/30"
        />
      ) : (
        <InitialsAvatar
          firstName={firstName}
          lastName={lastName}
          sizeClass="w-40 h-40 lg:w-48 lg:h-48 text-4xl lg:text-5xl"
        />
      )}

      {/* Info block */}
      <div className="min-w-0 flex-1">
        <h1 className="font-black uppercase italic tracking-tighter text-3xl lg:text-5xl text-white leading-none break-words">
          {displayName}
        </h1>

        <div className="mt-3 flex flex-wrap items-center gap-x-4 gap-y-2 text-sm">
          {numberLabel && (
            <span className="text-yellow-500 font-black text-xl shrink-0">
              {numberLabel}
            </span>
          )}
          {position && (
            <span className="font-black uppercase italic tracking-tighter text-zinc-300 text-base">
              {position}
            </span>
          )}
          {teamPosition && teamPosition !== position && (
            <span className="text-zinc-500 uppercase tracking-wider text-xs">
              {teamPosition}
            </span>
          )}
        </div>

        <p className="mt-2 text-zinc-400 text-sm font-semibold">{teamLabel}</p>
      </div>
    </div>
  );

  if (interactive && scoutingSlug) {
    return (
      <a
        href={`/players/${scoutingSlug}`}
        className="block hover:opacity-90 transition"
        aria-label={displayName}
      >
        {cardContent}
      </a>
    );
  }

  return cardContent;
}

// ── Compact variant ────────────────────────────────────────────────────────────

function CompactCard({
  playerPublicDTO,
  interactive,
}: {
  playerPublicDTO: PlayerPublicDTO;
  interactive: boolean;
}) {
  const { t } = useLanguage();
  const {
    firstName,
    lastName,
    position,
    number,
    photoUrl,
    verified,
    scoutingSlug,
  } = playerPublicDTO;

  const displayName =
    [firstName, lastName].filter(Boolean).join(' ') ||
    t('public.player.privacy.hidden');

  const verifiedLabel = t('public.playerCard.verified');

  const cardContent = (
    <div className="relative bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-xl p-3 flex items-center gap-3 shadow-md shadow-black/30 hover:bg-zinc-800/40 transition">
      {/* Photo / avatar */}
      {photoUrl ? (
        <img
          src={photoUrl}
          alt={t('public.playerCard.fallbackAlt')}
          className="w-12 h-12 rounded-xl object-cover border border-zinc-800 shrink-0"
        />
      ) : (
        <InitialsAvatar
          firstName={firstName}
          lastName={lastName}
          sizeClass="w-12 h-12 text-sm"
        />
      )}

      {/* Info */}
      <div className="min-w-0 flex-1">
        <div className="flex items-center gap-1.5">
          <span className="text-white font-bold truncate text-sm">
            {displayName}
          </span>
          {verified && <VerifiedBadge label={verifiedLabel} />}
        </div>
        {position && (
          <div className="font-black uppercase italic tracking-tighter text-zinc-400 text-xs mt-0.5">
            {position}
          </div>
        )}
      </div>

      {isPresent(number) && (
        <div className="shrink-0 text-zinc-400 font-bold text-sm tabular-nums">
          #{number}
        </div>
      )}
    </div>
  );

  if (interactive && scoutingSlug) {
    return (
      <a
        href={`/players/${scoutingSlug}`}
        className="block"
        aria-label={displayName}
      >
        {cardContent}
      </a>
    );
  }

  return cardContent;
}

// ── Public export ──────────────────────────────────────────────────────────────

export function PlayerCard({
  playerPublicDTO,
  variant,
  interactive = false,
}: PlayerCardProps) {
  if (variant === 'compact') {
    return (
      <CompactCard
        playerPublicDTO={playerPublicDTO}
        interactive={interactive}
      />
    );
  }

  return (
    <FullCard
      playerPublicDTO={playerPublicDTO}
      interactive={interactive}
    />
  );
}
