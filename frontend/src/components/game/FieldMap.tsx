import { cn } from '../../lib/utils';

const FieldMap = ({ activeField, tournamentType }: { activeField?: string; tournamentType: '7v7' | 'Flag' }) => {
  const fields = tournamentType === '7v7' 
    ? [
        { name: 'Field 1', x: 10, y: 15 },
        { name: 'Field 2', x: 55, y: 15 },
        { name: 'Field 3', x: 10, y: 58 },
        { name: 'Field 4', x: 55, y: 58 },
      ]
    : [
        { name: 'Field 3', x: 10, y: 15 },
        { name: 'Field 4', x: 55, y: 15 },
        { name: 'Field 5', x: 32, y: 58 },
      ];

  return (
    <div className="relative bg-zinc-900/60 border border-zinc-800 rounded-2xl p-8 h-72 overflow-hidden backdrop-blur-sm">
      {/* Gradient background */}
      <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_center,_rgba(34,197,94,0.03),_transparent_70%)]" />
      
      {/* Grid lines */}
      <div className="absolute inset-0 opacity-[0.03]">
        {[...Array(12)].map((_, i) => (
          <div key={`v${i}`} className="absolute border-l border-white" style={{ left: `${(i + 1) * 8}%`, top: 0, bottom: 0 }} />
        ))}
        {[...Array(6)].map((_, i) => (
          <div key={`h${i}`} className="absolute border-t border-white" style={{ top: `${(i + 1) * 15}%`, left: 0, right: 0 }} />
        ))}
      </div>

      {/* Center line */}
      <div className="absolute left-1/2 top-[10%] bottom-[10%] w-px bg-gradient-to-b from-transparent via-zinc-700/30 to-transparent" />

      {fields.map(field => {
        const isActive = activeField === field.name;
        return (
          <div
            key={field.name}
            className={cn(
              "absolute w-[35%] h-[35%] rounded-2xl border-2 flex flex-col items-center justify-center transition-all duration-500",
              isActive 
                ? "border-yellow-500 bg-yellow-500/10 shadow-[0_0_30px_rgba(234,179,8,0.2)]"
                : "border-zinc-700/50 bg-zinc-800/30 hover:border-zinc-600 hover:bg-zinc-800/50"
            )}
            style={{ left: `${field.x}%`, top: `${field.y}%` }}
          >
            {isActive && (
              <div className="absolute -top-1 -right-1 w-3 h-3 bg-green-500 rounded-full border-2 border-zinc-900 animate-pulse" />
            )}
            <span className={cn(
              "text-xs font-black uppercase tracking-widest",
              isActive ? "text-yellow-500" : "text-zinc-500"
            )}>
              {field.name}
            </span>
            {isActive && (
              <span className="text-[8px] text-green-400 font-bold uppercase tracking-widest mt-1">Live</span>
            )}
          </div>
        );
      })}
    </div>
  );
};

export default FieldMap;
