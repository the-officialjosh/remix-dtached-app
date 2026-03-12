import { describe, it, expect } from 'vitest';
import { getTaxForProvince, calculateTax } from '../tax';

describe('getTaxForProvince', () => {
  it('returns QST + GST for Quebec', () => {
    const tax = getTaxForProvince('QC');
    expect(tax.label).toBe('Quebec');
    expect(tax.totalRate).toBeCloseTo(0.14975);
    expect(tax.lines).toHaveLength(2);
    expect(tax.lines[0].name).toBe('GST');
    expect(tax.lines[1].name).toBe('QST');
  });

  it('handles province name "Quebec" (case insensitive)', () => {
    const tax = getTaxForProvince('quebec');
    expect(tax.label).toBe('Quebec');
    expect(tax.totalRate).toBeCloseTo(0.14975);
  });

  it('handles accented "Québec"', () => {
    const tax = getTaxForProvince('Québec');
    expect(tax.label).toBe('Quebec');
  });

  it('returns HST for Ontario', () => {
    const tax = getTaxForProvince('ON');
    expect(tax.label).toBe('Ontario');
    expect(tax.totalRate).toBe(0.13);
    expect(tax.lines).toHaveLength(1);
    expect(tax.lines[0].name).toBe('HST');
  });

  it('returns GST only for Alberta', () => {
    const tax = getTaxForProvince('AB');
    expect(tax.totalRate).toBe(0.05);
    expect(tax.lines).toHaveLength(1);
  });

  it('falls back to GST for unknown province', () => {
    const tax = getTaxForProvince('XX');
    expect(tax.totalRate).toBe(0.05);
  });

  it('falls back to GST for null', () => {
    const tax = getTaxForProvince(null);
    expect(tax.label).toBe('Default');
    expect(tax.totalRate).toBe(0.05);
  });
});

describe('calculateTax', () => {
  it('calculates Quebec tax on $100.00 (10000 cents)', () => {
    const result = calculateTax(10000, 'QC');
    expect(result.province).toBe('Quebec');
    // GST: 10000 * 0.05 = 500
    expect(result.lines[0].amountCents).toBe(500);
    // QST: 10000 * 0.09975 = 997.5 → 998 rounded
    expect(result.lines[1].amountCents).toBe(998);
    expect(result.totalTaxCents).toBe(1498);
    expect(result.totalCents).toBe(11498);
  });

  it('calculates Ontario HST on $50.00', () => {
    const result = calculateTax(5000, 'ON');
    expect(result.lines[0].amountCents).toBe(650); // 5000 * 0.13
    expect(result.totalCents).toBe(5650);
  });

  it('handles zero subtotal', () => {
    const result = calculateTax(0, 'QC');
    expect(result.totalTaxCents).toBe(0);
    expect(result.totalCents).toBe(0);
  });
});
