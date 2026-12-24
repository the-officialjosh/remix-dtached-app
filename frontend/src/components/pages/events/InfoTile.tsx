import React from 'react';

interface InfoTileProps {
  icon: React.ReactNode;
  label: string;
  value: string;
}

/** Info tile used in detail view grid */
export function InfoTile({ icon, label, value }: InfoTileProps) {
  return (
    <div className="bg-content-heading/[0.04] border border-white/[0.06] rounded-xl p-3.5">
      <div className="flex items-center gap-1.5 mb-1.5">
        {icon}
        <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest">{label}</p>
      </div>
      <p className="text-white font-bold text-sm leading-snug">{value}</p>
    </div>
  );
}
