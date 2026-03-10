/**
 * Canadian province/territory tax rates.
 * Tax is determined by the customer's location (province_state).
 *
 * HST provinces combine federal + provincial into a single rate.
 * GST+PST/QST provinces have two separate levies.
 * Territories and Alberta are GST-only (5%).
 */

type TaxBreakdown = {
  label: string;
  lines: { name: string; rate: number }[];
  totalRate: number;
};

const TAX_MAP: Record<string, TaxBreakdown> = {
  // HST provinces (single combined rate)
  ON:  { label: 'Ontario', lines: [{ name: 'HST', rate: 0.13 }], totalRate: 0.13 },
  NB:  { label: 'New Brunswick', lines: [{ name: 'HST', rate: 0.15 }], totalRate: 0.15 },
  NS:  { label: 'Nova Scotia', lines: [{ name: 'HST', rate: 0.15 }], totalRate: 0.15 },
  PE:  { label: 'PEI', lines: [{ name: 'HST', rate: 0.15 }], totalRate: 0.15 },
  NL:  { label: 'Newfoundland', lines: [{ name: 'HST', rate: 0.15 }], totalRate: 0.15 },

  // GST + PST/QST provinces
  QC:  { label: 'Quebec', lines: [{ name: 'GST', rate: 0.05 }, { name: 'QST', rate: 0.09975 }], totalRate: 0.14975 },
  BC:  { label: 'British Columbia', lines: [{ name: 'GST', rate: 0.05 }, { name: 'PST', rate: 0.07 }], totalRate: 0.12 },
  SK:  { label: 'Saskatchewan', lines: [{ name: 'GST', rate: 0.05 }, { name: 'PST', rate: 0.06 }], totalRate: 0.11 },
  MB:  { label: 'Manitoba', lines: [{ name: 'GST', rate: 0.05 }, { name: 'RST', rate: 0.07 }], totalRate: 0.12 },

  // GST-only provinces/territories
  AB:  { label: 'Alberta', lines: [{ name: 'GST', rate: 0.05 }], totalRate: 0.05 },
  NT:  { label: 'Northwest Territories', lines: [{ name: 'GST', rate: 0.05 }], totalRate: 0.05 },
  NU:  { label: 'Nunavut', lines: [{ name: 'GST', rate: 0.05 }], totalRate: 0.05 },
  YT:  { label: 'Yukon', lines: [{ name: 'GST', rate: 0.05 }], totalRate: 0.05 },
};

// Common province name mappings → abbreviation
const NAME_TO_CODE: Record<string, string> = {
  'quebec': 'QC', 'québec': 'QC', 'qc': 'QC',
  'ontario': 'ON', 'on': 'ON',
  'british columbia': 'BC', 'bc': 'BC',
  'alberta': 'AB', 'ab': 'AB',
  'saskatchewan': 'SK', 'sk': 'SK',
  'manitoba': 'MB', 'mb': 'MB',
  'new brunswick': 'NB', 'nb': 'NB',
  'nova scotia': 'NS', 'ns': 'NS',
  'prince edward island': 'PE', 'pei': 'PE', 'pe': 'PE',
  'newfoundland': 'NL', 'newfoundland and labrador': 'NL', 'nl': 'NL',
  'northwest territories': 'NT', 'nt': 'NT', 'nwt': 'NT',
  'nunavut': 'NU', 'nu': 'NU',
  'yukon': 'YT', 'yt': 'YT',
};

/**
 * Get tax breakdown for a province. Falls back to GST-only (5%) if unknown.
 */
export function getTaxForProvince(provinceState: string | null | undefined): TaxBreakdown {
  if (!provinceState) return { label: 'Default', lines: [{ name: 'GST', rate: 0.05 }], totalRate: 0.05 };

  const normalized = provinceState.trim().toLowerCase();
  const code = NAME_TO_CODE[normalized] || provinceState.trim().toUpperCase();
  return TAX_MAP[code] || { label: provinceState, lines: [{ name: 'GST', rate: 0.05 }], totalRate: 0.05 };
}

/**
 * Calculate tax lines from a subtotal in cents and a province.
 */
export function calculateTax(subtotalCents: number, provinceState: string | null | undefined) {
  const tax = getTaxForProvince(provinceState);
  const lines = tax.lines.map(l => ({
    name: `${l.name} (${(l.rate * 100).toFixed(l.rate === 0.09975 ? 3 : 0)}%)`,
    amountCents: Math.round(subtotalCents * l.rate),
  }));
  const totalTaxCents = lines.reduce((sum, l) => sum + l.amountCents, 0);
  return {
    province: tax.label,
    lines,
    subtotalCents,
    totalTaxCents,
    totalCents: subtotalCents + totalTaxCents,
  };
}
