import React, { useState, useRef, useCallback } from 'react';
import { Shield, BadgeCheck } from 'lucide-react';
import { QRCodeSVG } from 'qrcode.react';
import type { Player } from '../../types';

/**
 * Premium Digital Player Card — Flex-worthy athlete identity
 *
 * Features:
 *  - Holographic iridescent border glow (yellow → cyan → purple → pink)
 *  - Noise texture overlay for premium matte feel
 *  - Front: photo, name, team, position, jersey #, stats, verification
 *  - Back: team logo, QR code (player tag), verification badge
 *  - Tap-to-flip + swipe-to-flip interaction
 *  - 3D perspective flip with cubic-bezier easing
 */

interface DigitalPlayerCardProps {
  player: Player;
  teamLogoUrl?: string;
}

const CID = 'dpc';

export default function DigitalPlayerCard({ player, teamLogoUrl }: DigitalPlayerCardProps) {
  const [flipped, setFlipped] = useState(false);
  const touchStartRef = useRef({ x: 0, y: 0, time: 0 });

  const firstName = player.firstName || player.name?.split(' ')[0] || '';
  const lastName = player.lastName || player.name?.split(' ').slice(1).join(' ') || '';
  const position = player.position || '';
  const number = player.number ?? null;
  const teamName = player.teamName || '';
  const photo = player.playerPhotoUrl || player.photo || '';
  const tag = player.playerTag || '';
  const isVerified = !!player.isVerified;

  const tds = player.totalTouchdowns ?? 0;
  const yds = player.totalYards ?? 0;
  const rec = player.totalCatches ?? 0;
  const ints = player.totalInterceptions ?? 0;

  const qrValue = tag || `dtached:player:${firstName.toLowerCase()}-${lastName.toLowerCase()}`;

  const handleFlip = useCallback(() => setFlipped(f => !f), []);
  const handleTouchStart = useCallback((e: React.TouchEvent) => {
    touchStartRef.current = { x: e.touches[0].clientX, y: e.touches[0].clientY, time: Date.now() };
  }, []);
  const handleTouchEnd = useCallback((e: React.TouchEvent) => {
    const dx = e.changedTouches[0].clientX - touchStartRef.current.x;
    const dy = e.changedTouches[0].clientY - touchStartRef.current.y;
    const dt = Date.now() - touchStartRef.current.time;
    if (Math.abs(dx) > 50 && Math.abs(dx) > Math.abs(dy) * 1.5 && dt < 500) setFlipped(f => !f);
  }, []);

  return (
    <>
      <style>{`
        @keyframes ${CID}-holo {
          0%, 100% { background-position: 0% 50%; }
          50% { background-position: 100% 50%; }
        }
        @keyframes ${CID}-shine {
          0% { transform: translateX(-120%) rotate(25deg); }
          50% { transform: translateX(220%) rotate(25deg); }
          100% { transform: translateX(220%) rotate(25deg); }
        }
        @keyframes ${CID}-pulse {
          0%, 100% { opacity: 0.5; }
          50% { opacity: 1; }
        }
        @keyframes ${CID}-ring {
          0% { transform: scale(1); opacity: 0.4; }
          100% { transform: scale(1.8); opacity: 0; }
        }
        .${CID}-persp { perspective: 1200px; }
        .${CID}-inner {
          position: relative;
          transform-style: preserve-3d;
          transition: transform 0.7s cubic-bezier(0.4, 0, 0.2, 1);
        }
        .${CID}-inner.flipped { transform: rotateY(180deg); }
        .${CID}-face { backface-visibility: hidden; -webkit-backface-visibility: hidden; }
        .${CID}-back {
          position: absolute; top: 0; left: 0; right: 0; bottom: 0;
          transform: rotateY(180deg);
        }
        .${CID}-holo-border {
          background: linear-gradient(
            90deg,
            #eab308, #06b6d4, #a855f7, #ec4899, #f59e0b, #06b6d4, #eab308
          );
          background-size: 400% 400%;
          animation: ${CID}-holo 6s ease-in-out infinite;
        }
        .${CID}-holo-border::after {
          content: '';
          position: absolute;
          inset: -3px;
          border-radius: 30px;
          background: inherit;
          background-size: inherit;
          animation: inherit;
          filter: blur(16px);
          opacity: 0.35;
          z-index: -1;
        }
        .${CID}-shine-sweep {
          animation: ${CID}-shine 5s ease-in-out infinite;
        }
        .${CID}-v-pulse {
          animation: ${CID}-pulse 2s ease-in-out infinite;
        }
        .${CID}-v-ring {
          animation: ${CID}-ring 2s ease-out infinite;
        }
      `}</style>

      <div className={`${CID}-persp mx-auto w-full`}>
        <p className="text-center text-[9px] text-zinc-600 uppercase tracking-[0.2em] font-bold mb-3 select-none">
          {flipped ? '← Tap to see front' : 'Tap or swipe to flip →'}
        </p>

        <div
          className={`${CID}-inner cursor-pointer ${flipped ? 'flipped' : ''}`}
          onClick={handleFlip}
          onTouchStart={handleTouchStart}
          onTouchEnd={handleTouchEnd}
          role="button"
          tabIndex={0}
          aria-label={flipped ? 'Player card back — tap to flip' : 'Player card front — tap to flip'}
          onKeyDown={e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); handleFlip(); } }}
        >
          {/* ══════════════════════════ FRONT ══════════════════════════ */}
          <div className={`${CID}-face`}>
            <div className={`${CID}-holo-border relative rounded-[28px] p-[2px] shadow-2xl`}>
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
                      <span className="text-[120px] font-black text-yellow-500/10 italic uppercase tracking-tighter select-none leading-none">
                        {firstName?.[0] || '?'}{lastName?.[0] || '?'}
                      </span>
                    </div>
                  )}
                  {/* Depth gradients */}
                  <div className="absolute inset-0 bg-gradient-to-t from-black via-black/60 to-transparent" />
                  <div className="absolute inset-0 bg-gradient-to-br from-transparent via-transparent to-black/40" />
                </div>

                {/* Noise texture overlay */}
                <div
                  className="absolute inset-0 pointer-events-none opacity-[0.04] mix-blend-overlay"
                  style={{
                    backgroundImage: `url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='200' height='200'%3E%3Cfilter id='n'%3E%3CfeTurbulence baseFrequency='0.9' numOctaves='4' stitchTiles='stitch'/%3E%3C/filter%3E%3Crect width='100%25' height='100%25' filter='url(%23n)'/%3E%3C/svg%3E")`,
                  }}
                />

                {/* Shine sweep */}
                <div className="absolute inset-0 overflow-hidden pointer-events-none">
                  <div className={`${CID}-shine-sweep absolute top-0 -left-full w-1/3 h-full bg-gradient-to-r from-transparent via-white/[0.08] to-transparent`} />
                </div>

                {/* ── Top: Brand + Badge ── */}
                <div className="absolute top-0 left-0 right-0 p-4 flex items-start justify-between">
                  <div className="flex items-center gap-2">
                    <div className="bg-black/70 backdrop-blur-xl border border-yellow-500/30 rounded-xl px-3.5 py-1.5 shadow-lg shadow-yellow-500/10">
                      <span className="text-[9px] font-black text-yellow-500 uppercase tracking-[0.3em]">Dtached</span>
                    </div>
                    {isVerified ? (
                      <div className="relative">
                        <div className={`bg-emerald-500/25 backdrop-blur-xl border border-emerald-500/40 rounded-lg px-2.5 py-1.5 flex items-center gap-1 ${CID}-v-pulse`}>
                          <BadgeCheck className="w-3.5 h-3.5 text-emerald-400" />
                          <span className="text-[7px] font-black text-emerald-400 uppercase tracking-[0.1em]">Verified</span>
                        </div>
                        {/* Expanding ring */}
                        <div className={`absolute inset-0 rounded-lg border border-emerald-400/30 ${CID}-v-ring pointer-events-none`} />
                      </div>
                    ) : (
                      <div className="bg-amber-500/20 backdrop-blur-xl border border-amber-500/30 rounded-lg px-2.5 py-1.5">
                        <span className="text-[7px] font-black text-amber-400 uppercase tracking-[0.15em]">Unverified</span>
                      </div>
                    )}
                  </div>
                  {number !== null && number !== undefined && (
                    <div className="bg-black/70 backdrop-blur-xl border border-zinc-700/50 rounded-xl px-3 py-1.5">
                      <span className="text-2xl font-black text-white italic tracking-tight">#{number}</span>
                    </div>
                  )}
                </div>

                {/* Faint diagonal watermark */}
                <div className="absolute inset-0 flex items-center justify-center pointer-events-none overflow-hidden">
                  <span
                    className="text-[80px] font-black italic uppercase tracking-tighter text-white/[0.02] select-none whitespace-nowrap"
                    style={{ transform: 'rotate(-25deg)' }}
                  >
                    DTACHED
                  </span>
                </div>

                {/* ── Bottom: Player Info ── */}
                <div className="absolute bottom-0 left-0 right-0 p-5 space-y-2.5">
                  {/* Position badge */}
                  {position && (
                    <span className="inline-block bg-yellow-500/25 backdrop-blur-xl border border-yellow-500/40 rounded-lg px-3.5 py-1 text-[10px] font-black text-yellow-400 uppercase tracking-[0.2em] shadow-lg shadow-yellow-500/10">
                      {position}
                    </span>
                  )}

                  {/* Name — large impact typography */}
                  <div>
                    <p className="text-4xl sm:text-5xl font-black text-white italic uppercase tracking-tighter leading-[0.9]">
                      {firstName}
                    </p>
                    <p className="text-4xl sm:text-5xl font-black text-yellow-500 italic uppercase tracking-tighter leading-[0.9]">
                      {lastName}
                    </p>
                  </div>

                  {/* Team name */}
                  {teamName && (
                    <p className="text-[10px] text-zinc-400 font-bold uppercase tracking-[0.2em]">{teamName}</p>
                  )}

                  {/* Stats bar — enhanced cells */}
                  <div className="grid grid-cols-4 gap-1.5 pt-3 border-t border-zinc-700/40">
                    {[
                      { label: 'TDs', val: tds },
                      { label: 'YDS', val: yds },
                      { label: 'REC', val: rec },
                      { label: 'INT', val: ints },
                    ].map(s => (
                      <div key={s.label} className="text-center bg-black/40 backdrop-blur-sm rounded-lg py-2">
                        <p className="text-[7px] font-bold text-zinc-500 uppercase tracking-widest">{s.label}</p>
                        <p className="text-base font-black text-white tabular-nums">{s.val}</p>
                      </div>
                    ))}
                  </div>
                </div>
              </div>
            </div>
          </div>

          {/* ══════════════════════════ BACK ══════════════════════════ */}
          <div className={`${CID}-face ${CID}-back`}>
            <div className={`${CID}-holo-border relative rounded-[28px] p-[2px] shadow-2xl`}>
              <div
                className="relative rounded-[26px] overflow-hidden bg-gradient-to-br from-zinc-900 via-zinc-950 to-black flex flex-col items-center justify-center"
                style={{ aspectRatio: '2.5 / 3.5' }}
              >
                {/* Background pattern */}
                <div className="absolute inset-0 opacity-[0.03]" style={{
                  backgroundImage: `repeating-linear-gradient(45deg, transparent, transparent 10px, rgba(234,179,8,0.3) 10px, rgba(234,179,8,0.3) 11px)`,
                }} />

                {/* Radial glow */}
                <div className="absolute inset-0" style={{
                  background: 'radial-gradient(circle at 50% 40%, rgba(234,179,8,0.06) 0%, transparent 60%)',
                }} />

                {/* Noise texture */}
                <div
                  className="absolute inset-0 pointer-events-none opacity-[0.04] mix-blend-overlay"
                  style={{
                    backgroundImage: `url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='200' height='200'%3E%3Cfilter id='n'%3E%3CfeTurbulence baseFrequency='0.9' numOctaves='4' stitchTiles='stitch'/%3E%3C/filter%3E%3Crect width='100%25' height='100%25' filter='url(%23n)'/%3E%3C/svg%3E")`,
                  }}
                />

                {/* Top branding */}
                <div className="absolute top-5 left-0 right-0 text-center">
                  <span className="text-[9px] font-black text-yellow-500/50 uppercase tracking-[0.3em]">Official Player Card</span>
                </div>

                {/* Team logo */}
                <div className="mb-5 mt-6">
                  {teamLogoUrl ? (
                    <div className="w-28 h-28 rounded-2xl overflow-hidden border-2 border-zinc-700/50 shadow-xl bg-zinc-800/50 backdrop-blur-xl">
                      <img src={teamLogoUrl} alt={teamName || 'Team'} className="w-full h-full object-cover" referrerPolicy="no-referrer" />
                    </div>
                  ) : (
                    <div className="w-28 h-28 rounded-2xl border-2 border-zinc-700/50 bg-zinc-800/50 backdrop-blur-xl flex items-center justify-center">
                      <Shield className="w-12 h-12 text-zinc-700" />
                    </div>
                  )}
                  {teamName && (
                    <p className="text-[10px] text-zinc-400 font-bold uppercase tracking-[0.15em] text-center mt-3">{teamName}</p>
                  )}
                </div>

                {/* QR Code */}
                <div className="bg-zinc-100 rounded-2xl p-3.5 shadow-2xl shadow-black/50">
                  <QRCodeSVG
                    value={qrValue}
                    size={128}
                    bgColor="#ffffff"
                    fgColor="#18181b"
                    level="M"
                    includeMargin={false}
                  />
                </div>

                {/* Player info below QR */}
                <div className="mt-3.5 text-center">
                  <p className="text-sm font-black text-white italic uppercase tracking-tighter">
                    {firstName} {lastName}
                  </p>
                  <div className="flex items-center justify-center gap-2 mt-1">
                    {position && <span className="text-[9px] text-yellow-500 font-bold uppercase">{position}</span>}
                    {number !== null && number !== undefined && <span className="text-[9px] text-zinc-500 font-bold">#{number}</span>}
                  </div>
                  {tag && (
                    <p className="text-[8px] text-zinc-600 font-mono mt-1.5 uppercase tracking-widest">{tag}</p>
                  )}
                </div>

                {/* Verification badge */}
                <div className="absolute bottom-4 left-0 right-0 flex justify-center">
                  {isVerified ? (
                    <div className="flex items-center gap-1.5 bg-emerald-500/10 border border-emerald-500/20 rounded-full px-4 py-1.5">
                      <BadgeCheck className="w-3 h-3 text-emerald-400" />
                      <span className="text-[8px] font-black text-emerald-400 uppercase tracking-widest">Verified Player</span>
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
