export type UniformDesignPath = 'STANDARD' | 'CUSTOM';

export function addBusinessDays(from: Date, days: number): Date {
  const d = new Date(from);
  let remaining = days;
  while (remaining > 0) {
    d.setUTCDate(d.getUTCDate() + 1);
    const day = d.getUTCDay();
    if (day !== 0 && day !== 6) remaining--;
  }
  return d;
}

const WINDOWS: Record<UniformDesignPath, { minDays: number; maxDays: number }> = {
  STANDARD: { minDays: 20, maxDays: 30 },
  CUSTOM: { minDays: 30, maxDays: 40 },
};

export function estimateInHandRange(from: Date, path: UniformDesignPath): { start: Date; end: Date } {
  const { minDays, maxDays } = WINDOWS[path];
  return { start: addBusinessDays(from, minDays), end: addBusinessDays(from, maxDays) };
}

export function formatDateRange(start: Date, end: Date, locale: string): string {
  const fmt = new Intl.DateTimeFormat(locale, { month: 'short', day: 'numeric' });
  return `${fmt.format(start)} \u2013 ${fmt.format(end)}`;
}
