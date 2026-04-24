export const BATTLE_PALETTE: Array<{ code: string; hex: string; label: string }> = [
  { code: 'WHITE', hex: '#FFFFFF', label: 'White' },
  { code: 'STONE', hex: '#D6D3D1', label: 'Stone' },
  { code: 'LEAD', hex: '#52525B', label: 'Lead' },
  { code: 'BLACK', hex: '#000000', label: 'Black' },
  { code: 'PURPLE', hex: '#7E22CE', label: 'Purple' },
  { code: 'BURGUNDY', hex: '#7F1D1D', label: 'Burgundy' },
  { code: 'COFFEE', hex: '#4B3621', label: 'Coffee' },
  { code: 'BROWN', hex: '#78350F', label: 'Brown' },
  { code: 'SAND', hex: '#FDE68A', label: 'Sand' },
  { code: 'VEGAS_GOLD', hex: '#C5B358', label: 'Vegas Gold' },
  { code: 'ATHLETIC_GOLD', hex: '#FFB500', label: 'Athletic Gold' },
  { code: 'YELLOW', hex: '#FACC15', label: 'Yellow' },
  { code: 'ORANGE', hex: '#F97316', label: 'Orange' },
  { code: 'POWER_RED', hex: '#DC2626', label: 'Power Red' },
  { code: 'NAVY', hex: '#0C1E3C', label: 'Navy' },
  { code: 'ROYAL_BLUE', hex: '#1D4ED8', label: 'Royal Blue' },
  { code: 'LIGHT_BLUE', hex: '#38BDF8', label: 'Light Blue' },
  { code: 'TEAL', hex: '#0D9488', label: 'Teal' },
  { code: 'AQUA', hex: '#22D3EE', label: 'Aqua' },
  { code: 'DARK_GREEN', hex: '#065F46', label: 'Dark Green' },
  { code: 'GREEN', hex: '#16A34A', label: 'Green' },
  { code: 'KELLY_GREEN', hex: '#4AD066', label: 'Kelly Green' },
  { code: 'NEON_GREEN', hex: '#4ADE80', label: 'Neon Green' },
  { code: 'NEON_PINK', hex: '#EC4899', label: 'Neon Pink' },
];

interface ColorPickerProps {
  value: string | null;
  onChange: (code: string) => void;
  ariaLabel: string;
}

export function ColorPicker({ value, onChange, ariaLabel }: ColorPickerProps) {
  return (
    <div role="radiogroup" aria-label={ariaLabel} className="grid grid-cols-6 sm:grid-cols-8 gap-2">
      {BATTLE_PALETTE.map(({ code, hex, label }) => {
        const selected = value === code;
        return (
          <button
            key={code}
            type="button"
            role="radio"
            aria-checked={selected}
            aria-label={label}
            onClick={() => onChange(code)}
            className={`h-10 w-10 rounded-md border-2 transition ${selected ? 'border-yellow-500 ring-2 ring-yellow-500/40' : 'border-zinc-700/60 hover:border-zinc-500'}`}
            style={{ backgroundColor: hex }}
          />
        );
      })}
    </div>
  );
}
