import React, { useState, useRef } from 'react';
import { Shield } from 'lucide-react';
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

export default function DigitalPlayerCard({ player, teamLogoUrl }: DigitalPlayerCardProps) {
  const [flipped, setFlipped] = useState(false);
  const touchStartX = useRef(0);
  const touchStartY = useRef(0);

  const firstName = player.firstName || player.first_name || player.name?.split(' ')[0] || '';
  const lastName = player.lastName || player.last_name || player.name?.split(' ').slice(1).join(' ') || '';
  const position = player.position || '';
  const number = player.number ?? player.jerseyNumber ?? player.jersey_number ?? null;
  const teamName = player.teamName || player.team_name || '';
  const photo = player.photoUrl || player.photo_url || player.photo || '';
  const tag = player.playerTag || player.player_tag || '';
  const isVerified = player.isVerified || player.is_verified;

  const tds = player.totalTouchdowns ?? player.total_touchdowns ?? 0;
  const yds = player.totalYards ?? player.total_yards ?? 0;
  const rec = player.totalCatches ?? player.total_catches ?? 0;
  const ints = player.totalInterceptions ?? player.total_interceptions ?? 0;

  const handleTouchStart = (e: React.TouchEvent) => {
    touchStartX.current = e.touches[0].clientX;
    touchStartY.current = e.touches[0].clientY;
  };

  const handleTouchEnd = (e: React.TouchEvent) => {
    const dx = e.changedTouches[0].clientX - touchStartX.current;
    const dy = e.changedTouches[0].clientY - touchStartY.current;
    if (Math.abs(dx) > 50 && Math.abs(dx) > Math.abs(dy)) {
      setFlipped(f => !f);
    }
  };

  return (
    <>
      <style>{`
        @keyframes borderGlow {
          0% { background-position: 0% 50%; }
          50% { background-position: 100% 50%; }
          100% { background-position: 0% 50%; }
        }
        @keyframes cardShine {
          0% { transform: translateX(-100%) rotate(25deg); }
          100% { transform: translateX(200%) rotate(25deg); }
        }
        .card-perspective {
          perspective: 1200px;
        }
        .card-inner {
          transform-style: preserve-3d;
          transition: transform 0.7s cubic-bezier(0.4, 0.0, 0.2, 1);
        }
        .card-inner.flipped {
          transform: rotateY(180deg);
        }
        .card-face {
          backface-visibility: hidden;
          -webkit-backface-visibility: hidden;
        }
        .card-back {
          transform: rotateY(180deg);
        }
        .glow-border {
          background: linear-gradient(
            90deg,
            #eab308, #f59e0b, #fbbf24, #f59e0b, #eab308, #d97706, #eab308
          );
          background-size: 300% 300%;
          animation: borderGlow 4s ease-in-out infinite;
        }
        .card-shine {
          animation: cardShine 3s ease-in-out infinite;
          animation-delay: 1s;
        }
      `}</style>

      <div className="card-perspective mx-auto" style={{ maxWidth: 380 }}>
        {/* Tap hint */}
        <p className="text-center text-[9px] text-zinc-600 uppercase tracking-[0.2em] font-bold mb-3">
          {flipped ? '← Tap to see front' : 'Tap or swipe to flip →'}
        </p>

        <div
          className={`card-inner cursor-pointer ${flipped ? 'flipped' : ''}`}
          onClick={() => setFlipped(f => !f)}
          onTouchStart={handleTouchStart}
          onTouchEnd={handleTouchEnd}
        >
          {/* ══════════ FRONT ══════════ */}
          <div className="card-face relative">
            {/* Glowing border wrapper */}
            <div className="glow-border rounded-[28px] p-[2px] shadow-2xl shadow-yellow-500/10">
              <div className="relative rounded-[26px] overflow-hidden bg-gradient-to-br from-zinc-900 via-zinc-950 to-black" style={{ aspectRatio: '2.5/3.5' }}>

                {/* Photo */}
                <div className="absolute inset-0">
                  {photo ? (
                    <img
                      src={photo}
                      alt={`${firstName} ${lastName}`}
                      className="w-full h-full object-cover"
                      style={{ objectPosition: 'center top' }}
                    />
                  ) : (
                    <div className="w-full h-full bg-gradient-to-br from-zinc-800 via-zinc-900 to-black flex items-center justify-center">
                      <span className="text-7xl font-black text-yellow-500/20 italic uppercase tracking-tighter">
                        {firstName[0]}{lastName[0]}
                      </span>
                    </div>
                  )}
                  {/* Gradient overlay */}
                  <div className="absolute inset-0 bg-gradient-to-t from-black via-black/60 to-transparent" />
                </div>

                {/* Shine effect */}
                <div className="absolute inset-0 overflow-hidden pointer-events-none">
                  <div className="card-shine absolute top-0 -left-full w-1/3 h-full bg-gradient-to-r from-transparent via-white/5 to-transparent" />
                </div>

                {/* Top badge area */}
                <div className="absolute top-0 left-0 right-0 p-4 flex items-start justify-between">
                  <div className="flex items-center gap-2">
                    <div className="bg-black/60 backdrop-blur-xl border border-yellow-500/20 rounded-xl px-3 py-1.5">
                      <span className="text-[8px] font-black text-yellow-500 uppercase tracking-[0.25em]">Dtached</span>
                    </div>
                    {isVerified && (
                      <div className="bg-green-500/20 backdrop-blur-xl border border-green-500/30 rounded-lg px-2 py-1.5">
                        <Shield className="w-3 h-3 text-green-400" />
                      </div>
                    )}
                  </div>
                  {number != null && (
                    <div className="bg-black/60 backdrop-blur-xl border border-zinc-700/50 rounded-xl px-3 py-1.5">
                      <span className="text-xl font-black text-white italic">#{number}</span>
                    </div>
                  )}
                </div>

                {/* Bottom info area */}
                <div className="absolute bottom-0 left-0 right-0 p-5 space-y-3">
                  {/* Position badge */}
                  {position && (
                    <span className="inline-block bg-yellow-500/20 backdrop-blur-xl border border-yellow-500/30 rounded-lg px-3 py-1 text-[10px] font-black text-yellow-400 uppercase tracking-[0.2em]">
                      {position}
                    </span>
                  )}

                  {/* Name */}
                  <div>
                    <p className="text-3xl font-black text-white italic uppercase tracking-tighter leading-none">
                      {firstName}
                    </p>
                    <p className="text-3xl font-black text-yellow-500 italic uppercase tracking-tighter leading-none">
                      {lastName}
                    </p>
                  </div>

                  {/* Team */}
                  {teamName && (
                    <p className="text-[10px] text-zinc-400 font-bold uppercase tracking-[0.2em]">{teamName}</p>
                  )}

                  {/* Stats bar */}
                  <div className="grid grid-cols-4 gap-1 pt-2 border-t border-zinc-700/50">
                    {[
                      { label: 'TDs', val: tds },
                      { label: 'YDS', val: yds },
                      { label: 'REC', val: rec },
                      { label: 'INT', val: ints },
                    ].map(s => (
                      <div key={s.label} className="text-center">
                        <p className="text-[7px] font-bold text-zinc-600 uppercase tracking-widest">{s.label}</p>
                        <p className="text-sm font-mono font-bold text-white">{s.val}</p>
                      </div>
                    ))}
                  </div>
                </div>
              </div>
            </div>
          </div>

          {/* ══════════ BACK ══════════ */}
          <div className="card-face card-back absolute inset-0">
            <div className="glow-border rounded-[28px] p-[2px] shadow-2xl shadow-yellow-500/10">
              <div className="relative rounded-[26px] overflow-hidden bg-gradient-to-br from-zinc-900 via-zinc-950 to-black flex flex-col items-center justify-center" style={{ aspectRatio: '2.5/3.5' }}>
                
                {/* Background pattern */}
                <div className="absolute inset-0 opacity-5">
                  <div className="w-full h-full" style={{
                    backgroundImage: `repeating-linear-gradient(45deg, transparent, transparent 10px, rgba(234,179,8,0.1) 10px, rgba(234,179,8,0.1) 11px)`,
                  }} />
                </div>

                {/* Top branding */}
                <div className="absolute top-5 left-0 right-0 text-center">
                  <span className="text-[9px] font-black text-yellow-500/60 uppercase tracking-[0.3em]">Official Player Card</span>
                </div>

                {/* Team logo */}
                <div className="mb-6 mt-8">
                  {teamLogoUrl ? (
                    <div className="w-24 h-24 rounded-2xl overflow-hidden border-2 border-zinc-700/50 shadow-xl bg-zinc-800/50 backdrop-blur-xl">
                      <img src={teamLogoUrl} alt="Team" className="w-full h-full object-cover" />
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

                {/* QR Code area */}
                <div className="bg-white rounded-2xl p-3 shadow-2xl">
                  <QRCodeSVG
                    value={tag || `dtached:${firstName}-${lastName}`}
                    size={112}
                    bgColor="#ffffff"
                    fgColor="#18181b"
                    level="M"
                    includeMargin={false}
                  />
                </div>

                {/* Player info below QR */}
                <div className="mt-4 text-center">
                  <p className="text-sm font-black text-white italic uppercase tracking-tighter">
                    {firstName} {lastName}
                  </p>
                  <div className="flex items-center justify-center gap-2 mt-1">
                    {position && <span className="text-[9px] text-yellow-500 font-bold uppercase">{position}</span>}
                    {number != null && <span className="text-[9px] text-zinc-500 font-bold">#{number}</span>}
                  </div>
                  {tag && (
                    <p className="text-[8px] text-zinc-600 font-mono mt-2 uppercase tracking-widest">{tag}</p>
                  )}
                </div>

                {/* Verification badge */}
                {isVerified && (
                  <div className="absolute bottom-5 left-0 right-0 flex justify-center">
                    <div className="flex items-center gap-1.5 bg-green-500/10 border border-green-500/20 rounded-full px-4 py-1.5">
                      <Shield className="w-3 h-3 text-green-400" />
                      <span className="text-[8px] font-black text-green-400 uppercase tracking-widest">Verified Player</span>
                    </div>
                  </div>
                )}
              </div>
            </div>
          </div>
        </div>
      </div>
    </>
  );
}
