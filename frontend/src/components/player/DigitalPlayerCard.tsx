import React, { useState, useRef, useCallback } from 'react';
import { Shield, BadgeCheck } from 'lucide-react';
import { QRCodeSVG } from 'qrcode.react';

/**
 * Premium Digital Player Card — Tasks 1.2–1.9
 * 
 * Features:
 *  - Glassmorphism card with animated glowing border  
 *  - Front: profile photo, name, team, position, jersey #, stats
 *  - Back: team logo, QR code (player tag), verification badge
 *  - Tap-to-flip + swipe-to-flip interaction
 *  - CSS keyframe animations for border glow rotation
 */

interface DigitalPlayerCardProps {
  player: {
    firstName?: string;
    lastName?: string;
    first_name?: string;
    last_name?: string;
    name?: string;
    position?: string;
    number?: number;
    jerseyNumber?: number;
    jersey_number?: number;
    teamName?: string;
    team_name?: string;
    photoUrl?: string;
    photo_url?: string;
    photo?: string;
    playerPhotoUrl?: string;
    player_photo_url?: string;
    playerTag?: string;
    player_tag?: string;
    isVerified?: boolean;
    is_verified?: boolean;
    totalTouchdowns?: number;
    total_touchdowns?: number;
    totalYards?: number;
    total_yards?: number;
    totalCatches?: number;
    total_catches?: number;
    totalInterceptions?: number;
    total_interceptions?: number;
  };
  teamLogoUrl?: string;
}

// Unique CSS class prefix to avoid style collisions in production
const CARD_ID = 'dpc';

export default function DigitalPlayerCard({ player, teamLogoUrl }: DigitalPlayerCardProps) {
  const [flipped, setFlipped] = useState(false);
  const touchStartRef = useRef({ x: 0, y: 0, time: 0 });

  const firstName = player.firstName || player.first_name || player.name?.split(' ')[0] || '';
  const lastName = player.lastName || player.last_name || player.name?.split(' ').slice(1).join(' ') || '';
  const position = player.position || '';
  const number = player.number ?? player.jerseyNumber ?? player.jersey_number ?? null;
  const teamName = player.teamName || player.team_name || '';
  const photo = player.playerPhotoUrl || player.player_photo_url || player.photoUrl || player.photo_url || player.photo || '';
  const tag = player.playerTag || player.player_tag || '';
  const isVerified = player.isVerified || player.is_verified;

  const tds = player.totalTouchdowns ?? player.total_touchdowns ?? 0;
  const yds = player.totalYards ?? player.total_yards ?? 0;
  const rec = player.totalCatches ?? player.total_catches ?? 0;
  const ints = player.totalInterceptions ?? player.total_interceptions ?? 0;

  // QR data — use the player tag which is the real scannable identifier
  const qrValue = tag || `dtached:player:${firstName.toLowerCase()}-${lastName.toLowerCase()}`;

  const handleFlip = useCallback(() => setFlipped(f => !f), []);

  const handleTouchStart = useCallback((e: React.TouchEvent) => {
    touchStartRef.current = {
      x: e.touches[0].clientX,
      y: e.touches[0].clientY,
      time: Date.now(),
    };
  }, []);

  const handleTouchEnd = useCallback((e: React.TouchEvent) => {
    const dx = e.changedTouches[0].clientX - touchStartRef.current.x;
    const dy = e.changedTouches[0].clientY - touchStartRef.current.y;
    const dt = Date.now() - touchStartRef.current.time;
    // Swipe detection: horizontal > 50px, more horizontal than vertical, and within 500ms
    if (Math.abs(dx) > 50 && Math.abs(dx) > Math.abs(dy) * 1.5 && dt < 500) {
      setFlipped(f => !f);
    }
  }, []);

  return (
    <>
      <style>{`
        @keyframes ${CARD_ID}-glow {
          0%, 100% { background-position: 0% 50%; }
          50% { background-position: 100% 50%; }
        }
        @keyframes ${CARD_ID}-shine {
          0% { transform: translateX(-120%) rotate(25deg); }
          50% { transform: translateX(220%) rotate(25deg); }
          100% { transform: translateX(220%) rotate(25deg); }
        }
        @keyframes ${CARD_ID}-pulse {
          0%, 100% { opacity: 0.4; }
          50% { opacity: 0.8; }
        }
        .${CARD_ID}-perspective {
          perspective: 1200px;
        }
        .${CARD_ID}-inner {
          position: relative;
          transform-style: preserve-3d;
          transition: transform 0.7s cubic-bezier(0.4, 0.0, 0.2, 1);
        }
        .${CARD_ID}-inner.flipped {
          transform: rotateY(180deg);
        }
        .${CARD_ID}-face {
          backface-visibility: hidden;
          -webkit-backface-visibility: hidden;
        }
        .${CARD_ID}-back {
          position: absolute;
          top: 0;
          left: 0;
          right: 0;
          bottom: 0;
          transform: rotateY(180deg);
        }
        .${CARD_ID}-glow-border {
          background: linear-gradient(
            90deg,
            #eab308, #f59e0b, #fbbf24, #f59e0b, #eab308, #d97706, #eab308
          );
          background-size: 300% 300%;
          animation: ${CARD_ID}-glow 4s ease-in-out infinite;
        }
        .${CARD_ID}-glow-border::after {
          content: '';
          position: absolute;
          inset: -2px;
          border-radius: 30px;
          background: inherit;
          background-size: inherit;
          animation: inherit;
          filter: blur(12px);
          opacity: 0.3;
          z-index: -1;
        }
        .${CARD_ID}-shine {
          animation: ${CARD_ID}-shine 4s ease-in-out infinite;
        }
        .${CARD_ID}-verified-pulse {
          animation: ${CARD_ID}-pulse 2s ease-in-out infinite;
        }
      `}</style>

      <div className={`${CARD_ID}-perspective mx-auto`} style={{ maxWidth: 380 }}>
        {/* Tap/Swipe hint */}
        <p className="text-center text-[9px] text-zinc-600 uppercase tracking-[0.2em] font-bold mb-3 select-none">
          {flipped ? '← Tap to see front' : 'Tap or swipe to flip →'}
        </p>

        <div
          className={`${CARD_ID}-inner cursor-pointer ${flipped ? 'flipped' : ''}`}
          onClick={handleFlip}
          onTouchStart={handleTouchStart}
          onTouchEnd={handleTouchEnd}
          role="button"
          tabIndex={0}
          aria-label={flipped ? 'Player card back - tap to flip to front' : 'Player card front - tap to flip to back'}
          onKeyDown={(e) => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); handleFlip(); } }}
        >
          {/* ══════════════════════════ FRONT ══════════════════════════ */}
          <div className={`${CARD_ID}-face`}>
            {/* Glowing border wrapper */}
            <div className={`${CARD_ID}-glow-border relative rounded-[28px] p-[2px] shadow-2xl shadow-yellow-500/10`}>
              <div 
                className="relative rounded-[26px] overflow-hidden bg-gradient-to-br from-zinc-900 via-zinc-950 to-black"
                style={{ aspectRatio: '2.5 / 3.5' }}
              >
                {/* Player Photo */}
                <div className="absolute inset-0">
                  {photo ? (
                    <img
                      src={photo}
                      alt={`${firstName} ${lastName}`}
                      className="w-full h-full object-cover"
                      style={{ objectPosition: 'center 20%' }}
                      loading="eager"
                      referrerPolicy="no-referrer"
                    />
                  ) : (
                    <div className="w-full h-full bg-gradient-to-br from-zinc-800 via-zinc-900 to-black flex items-center justify-center">
                      <span className="text-8xl font-black text-yellow-500/15 italic uppercase tracking-tighter select-none">
                        {firstName?.[0] || '?'}{lastName?.[0] || '?'}
                      </span>
                    </div>
                  )}
                  {/* Multi-stop gradient for depth */}
                  <div className="absolute inset-0 bg-gradient-to-t from-black via-black/50 to-transparent" />
                  <div className="absolute inset-0 bg-gradient-to-br from-transparent via-transparent to-black/30" />
                </div>

                {/* Animated shine sweep */}
                <div className="absolute inset-0 overflow-hidden pointer-events-none">
                  <div className={`${CARD_ID}-shine absolute top-0 -left-full w-1/3 h-full bg-gradient-to-r from-transparent via-white/[0.07] to-transparent`} />
                </div>

                {/* ── Top: Brand + Badge ── */}
                <div className="absolute top-0 left-0 right-0 p-4 flex items-start justify-between">
                  <div className="flex items-center gap-2">
                    <div className="bg-black/60 backdrop-blur-xl border border-yellow-500/20 rounded-xl px-3 py-1.5">
                      <span className="text-[8px] font-black text-yellow-500 uppercase tracking-[0.25em]">Dtached</span>
                    </div>
                    {isVerified ? (
                      <div className={`bg-green-500/20 backdrop-blur-xl border border-green-500/30 rounded-lg px-2 py-1.5 ${CARD_ID}-verified-pulse`}>
                        <BadgeCheck className="w-3.5 h-3.5 text-green-400" />
                      </div>
                    ) : (
                      <div className="bg-amber-500/20 backdrop-blur-xl border border-amber-500/30 rounded-lg px-2.5 py-1.5">
                        <span className="text-[7px] font-black text-amber-400 uppercase tracking-[0.15em]">Unverified</span>
                      </div>
                    )}
                  </div>
                  {number != null && (
                    <div className="bg-black/60 backdrop-blur-xl border border-zinc-700/50 rounded-xl px-3 py-1.5">
                      <span className="text-xl font-black text-white italic tracking-tight">#{number}</span>
                    </div>
                  )}
                </div>

                {/* ── Bottom: Player Info ── */}
                <div className="absolute bottom-0 left-0 right-0 p-5 space-y-2.5">
                  {/* Position badge */}
                  {position && (
                    <span className="inline-block bg-yellow-500/20 backdrop-blur-xl border border-yellow-500/30 rounded-lg px-3 py-1 text-[10px] font-black text-yellow-400 uppercase tracking-[0.2em]">
                      {position}
                    </span>
                  )}

                  {/* Name — split lines for impact */}
                  <div>
                    <p className="text-3xl font-black text-white italic uppercase tracking-tighter leading-[0.95]">
                      {firstName}
                    </p>
                    <p className="text-3xl font-black text-yellow-500 italic uppercase tracking-tighter leading-[0.95]">
                      {lastName}
                    </p>
                  </div>

                  {/* Team name */}
                  {teamName && (
                    <p className="text-[10px] text-zinc-400 font-bold uppercase tracking-[0.2em]">{teamName}</p>
                  )}

                  {/* Stats bar */}
                  <div className="grid grid-cols-4 gap-1 pt-2.5 border-t border-zinc-700/40">
                    {[
                      { label: 'TDs', val: tds },
                      { label: 'YDS', val: yds },
                      { label: 'REC', val: rec },
                      { label: 'INT', val: ints },
                    ].map(s => (
                      <div key={s.label} className="text-center">
                        <p className="text-[7px] font-bold text-zinc-600 uppercase tracking-widest">{s.label}</p>
                        <p className="text-sm font-mono font-bold text-white tabular-nums">{s.val}</p>
                      </div>
                    ))}
                  </div>
                </div>
              </div>
            </div>
          </div>

          {/* ══════════════════════════ BACK ══════════════════════════ */}
          <div className={`${CARD_ID}-face ${CARD_ID}-back`}>
            <div className={`${CARD_ID}-glow-border relative rounded-[28px] p-[2px] shadow-2xl shadow-yellow-500/10`}>
              <div 
                className="relative rounded-[26px] overflow-hidden bg-gradient-to-br from-zinc-900 via-zinc-950 to-black flex flex-col items-center justify-center"
                style={{ aspectRatio: '2.5 / 3.5' }}
              >
                {/* Background pattern */}
                <div className="absolute inset-0 opacity-[0.03]" style={{
                  backgroundImage: `repeating-linear-gradient(45deg, transparent, transparent 10px, rgba(234,179,8,0.3) 10px, rgba(234,179,8,0.3) 11px)`,
                }} />

                {/* Dim radial glow behind logo */}
                <div className="absolute inset-0 bg-radial-gradient" style={{
                  background: 'radial-gradient(circle at 50% 40%, rgba(234,179,8,0.06) 0%, transparent 60%)',
                }} />

                {/* Top branding */}
                <div className="absolute top-5 left-0 right-0 text-center">
                  <span className="text-[9px] font-black text-yellow-500/50 uppercase tracking-[0.3em]">Official Player Card</span>
                </div>

                {/* Team logo */}
                <div className="mb-5 mt-6">
                  {teamLogoUrl ? (
                    <div className="w-24 h-24 rounded-2xl overflow-hidden border-2 border-zinc-700/50 shadow-xl bg-zinc-800/50 backdrop-blur-xl">
                      <img src={teamLogoUrl} alt={teamName || 'Team'} className="w-full h-full object-cover" referrerPolicy="no-referrer" />
                    </div>
                  ) : (
                    <div className="w-24 h-24 rounded-2xl border-2 border-zinc-700/50 bg-zinc-800/50 backdrop-blur-xl flex items-center justify-center">
                      <Shield className="w-10 h-10 text-zinc-700" />
                    </div>
                  )}
                  {teamName && (
                    <p className="text-[10px] text-zinc-400 font-bold uppercase tracking-[0.15em] text-center mt-3">{teamName}</p>
                  )}
                </div>

                {/* QR Code */}
                <div className="bg-white rounded-2xl p-3 shadow-2xl shadow-black/50">
                  <QRCodeSVG
                    value={qrValue}
                    size={112}
                    bgColor="#ffffff"
                    fgColor="#18181b"
                    level="M"
                    includeMargin={false}
                  />
                </div>

                {/* Player info below QR */}
                <div className="mt-3 text-center">
                  <p className="text-sm font-black text-white italic uppercase tracking-tighter">
                    {firstName} {lastName}
                  </p>
                  <div className="flex items-center justify-center gap-2 mt-1">
                    {position && <span className="text-[9px] text-yellow-500 font-bold uppercase">{position}</span>}
                    {number != null && <span className="text-[9px] text-zinc-500 font-bold">#{number}</span>}
                  </div>
                  {tag && (
                    <p className="text-[8px] text-zinc-600 font-mono mt-1.5 uppercase tracking-widest">{tag}</p>
                  )}
                </div>

                {/* Verification badge */}
                <div className="absolute bottom-4 left-0 right-0 flex justify-center">
                  {isVerified ? (
                    <div className="flex items-center gap-1.5 bg-green-500/10 border border-green-500/20 rounded-full px-4 py-1.5">
                      <BadgeCheck className="w-3 h-3 text-green-400" />
                      <span className="text-[8px] font-black text-green-400 uppercase tracking-widest">Verified Player</span>
                    </div>
                  ) : (
                    <div className="flex items-center gap-1.5 bg-amber-500/10 border border-amber-500/20 rounded-full px-4 py-1.5">
                      <Shield className="w-3 h-3 text-amber-400" />
                      <span className="text-[8px] font-black text-amber-400 uppercase tracking-widest">Unverified</span>
                    </div>
                  )}
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </>
  );
}
