import { describe, it, expect } from 'vitest';
import { translations } from '../translations';

describe('translations', () => {
  const keys = Object.keys(translations);

  it('should have at least 50 translation keys', () => {
    expect(keys.length).toBeGreaterThanOrEqual(50);
  });

  it('every key should have both fr and en values', () => {
    const missingFr: string[] = [];
    const missingEn: string[] = [];

    for (const key of keys) {
      const entry = translations[key];
      if (!entry.fr && entry.fr !== '') missingFr.push(key);
      if (!entry.en && entry.en !== '') missingEn.push(key);
    }

    expect(missingFr).toEqual([]);
    expect(missingEn).toEqual([]);
  });

  it('no key should have empty string for both fr and en', () => {
    const bothEmpty: string[] = [];
    for (const key of keys) {
      const entry = translations[key];
      if (entry.fr === '' && entry.en === '') bothEmpty.push(key);
    }
    expect(bothEmpty).toEqual([]);
  });

  it('should have navigation keys', () => {
    expect(translations['nav.leaderboard']).toBeDefined();
    expect(translations['nav.standings']).toBeDefined();
    expect(translations['nav.schedule']).toBeDefined();
    expect(translations['nav.media']).toBeDefined();
    expect(translations['nav.contact']).toBeDefined();
  });

  it('nav keys should have different FR and EN values', () => {
    const entry = translations['nav.leaderboard'];
    expect(entry.fr).not.toBe(entry.en);
  });
});
