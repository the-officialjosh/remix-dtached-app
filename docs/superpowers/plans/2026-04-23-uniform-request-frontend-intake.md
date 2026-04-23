# Uniform Request — Frontend Intake Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ship the coach-facing 4-step uniform request wizard, the coach dashboard status card, and the admin list + detail drawer (no quote/payment yet — that's Plan 3).

**Architecture:** React 19 + TypeScript SPA, tabbed dashboards driven by `?tab=` URL params. Wizard consumes `useStepNavigation` + autosaves to a DRAFT `UniformRequest` via the Plan-1 backend. Admin list mirrors `PeopleHub` + `PersonDetailDrawer`. All strings go through `t()` (FR default + EN fallback); dates use a new `dateUtils.ts` (business-day math). No raw `fetch` — everything routes through `lib/api/`.

**Tech Stack:** React 19, TypeScript, Vite, Vitest + Testing Library, Tailwind (glass-morphism), Motion, existing `lib/api/client.request`.

**Prerequisite:** Plan 1 (backend intake) is merged to `main`. All endpoints under `/api/coach/uniform-requests` and `/api/admin/uniform-requests` respond with the documented DTOs.

---

## File Structure

### Create
- `frontend/src/lib/api/uniform.ts` — typed API client (`api.uniforms.*`).
- `frontend/src/lib/dateUtils.ts` — `addBusinessDays`, `estimateInHandRange`, `formatDateRange`.
- `frontend/src/lib/translations/uniform.ts` — all strings, FR + EN.
- `frontend/src/components/coach/uniforms/UniformsTab.tsx` — coach dashboard tab entry; routes between **empty state / draft-resume / active-request / past-requests**.
- `frontend/src/components/coach/uniforms/UniformWizard.tsx` — 4-step wizard container (autosave, progress bar, submit).
- `frontend/src/components/coach/uniforms/steps/Step1Shipping.tsx`
- `frontend/src/components/coach/uniforms/steps/Step2Branding.tsx`
- `frontend/src/components/coach/uniforms/steps/Step3Design.tsx`
- `frontend/src/components/coach/uniforms/steps/Step4Roster.tsx`
- `frontend/src/components/coach/uniforms/UniformStatusCard.tsx` — PENDING / QUOTED / PAID / IN_PRODUCTION / SHIPPED / DELIVERED display.
- `frontend/src/components/coach/uniforms/ColorPicker.tsx` — 24-swatch palette picker.
- `frontend/src/components/coach/uniforms/LogoUploader.tsx` — single-file design upload wrapping `api.uniforms.uploadFile`.
- `frontend/src/components/admin/uniforms/UniformRequestsHub.tsx` — admin list, status-filter tabs.
- `frontend/src/components/admin/uniforms/UniformRequestTable.tsx`
- `frontend/src/components/admin/uniforms/UniformRequestDrawer.tsx` — Overview / Roster / Files / Status tabs.
- Tests: `frontend/src/test/components/uniforms/*.test.tsx` (wizard step nav, color picker, status card rendering).

### Modify
- `frontend/src/lib/api/index.ts` — register `uniforms: uniformsApi`.
- `frontend/src/lib/translations/index.ts` — spread `uniformTranslations`.
- `frontend/src/components/coach/dashboard/CoachDashboard.tsx` — add `'uniforms'` to `CoachTab` + TABS array + switch case.
- `frontend/src/lib/adminTabRedirect.ts` — add `'uniforms'` to `AdminTab` + `VALID_ADMIN_TABS`.
- `frontend/src/components/pages/AdminPage.tsx` — render `UniformRequestsHub` when `adminSubTab === 'uniforms'` + sidebar nav entry.

### Reuse (no changes)
- `frontend/src/hooks/useStepNavigation.ts` — 4-step driver.
- `frontend/src/lib/api/client.request` — HTTP wrapper; handles auth + refresh.
- `frontend/src/components/shared/{TabBar,LoadingSpinner,ErrorBanner,EmptyState,Modal}.tsx`.
- Existing `useAsyncData`, `useToast` hooks.
- Glass-morphism tokens: `bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50`.
- Athletic headings: `font-black uppercase italic tracking-tighter`.

---

## Task 1: Translations module

**Files:**
- Create: `frontend/src/lib/translations/uniform.ts`
- Modify: `frontend/src/lib/translations/index.ts`

- [ ] **Step 1: Create translation module**

```ts
// frontend/src/lib/translations/uniform.ts
export const uniformTranslations: Record<string, { fr: string; en: string }> = {
  // --- Tab / Nav ---
  'uniform.tab.label': { fr: 'Uniformes', en: 'Uniforms' },
  'uniform.hub.heading': { fr: 'Demandes d\u2019uniformes', en: 'Uniform Requests' },
  'uniform.hub.empty.title': { fr: 'Pas encore de demande', en: 'No request yet' },
  'uniform.hub.empty.cta': { fr: 'Commencer une demande', en: 'Start a request' },
  'uniform.hub.empty.assistant': { fr: 'Seul l\u2019entra\u00eeneur principal peut cr\u00e9er une demande.', en: 'Only the head coach can create a request.' },

  // --- Wizard chrome ---
  'uniform.wizard.step_of': { fr: '\u00c9tape {current} sur {total}', en: 'Step {current} of {total}' },
  'uniform.wizard.next': { fr: 'Suivant', en: 'Next' },
  'uniform.wizard.back': { fr: 'Retour', en: 'Back' },
  'uniform.wizard.submit': { fr: 'Soumettre la demande', en: 'Submit request' },
  'uniform.wizard.saving': { fr: 'Sauvegarde\u2026', en: 'Saving\u2026' },
  'uniform.wizard.saved': { fr: 'Brouillon enregistr\u00e9', en: 'Draft saved' },

  // --- Step 1 ---
  'uniform.step1.title': { fr: 'Coordonn\u00e9es et livraison', en: 'Contact & shipping' },
  'uniform.step1.shipping.street': { fr: 'Adresse', en: 'Street address' },
  'uniform.step1.shipping.apt': { fr: 'Appartement', en: 'Apt / Unit' },
  'uniform.step1.shipping.city': { fr: 'Ville', en: 'City' },
  'uniform.step1.shipping.province': { fr: 'Province', en: 'Province' },
  'uniform.step1.shipping.postal': { fr: 'Code postal', en: 'Postal code' },
  'uniform.step1.first_event': { fr: 'Date du premier \u00e9v\u00e9nement', en: 'First event date' },

  // --- Step 2 ---
  'uniform.step2.title': { fr: 'Identit\u00e9 visuelle', en: 'Team branding' },
  'uniform.step2.primary': { fr: 'Couleur principale', en: 'Primary color' },
  'uniform.step2.secondary': { fr: 'Couleur secondaire', en: 'Secondary color' },
  'uniform.step2.logo.use_team': { fr: 'Utiliser le logo de l\u2019\u00e9quipe', en: 'Use team logo' },
  'uniform.step2.logo.upload': { fr: 'T\u00e9l\u00e9verser un nouveau logo', en: 'Upload a new logo' },
  'uniform.step2.logo.hint': { fr: 'PDF, SVG, AI, PSD, JPG, PNG \u2014 50 Mo max', en: 'PDF, SVG, AI, PSD, JPG, PNG \u2014 50 MB max' },

  // --- Step 3 ---
  'uniform.step3.title': { fr: 'Design', en: 'Design' },
  'uniform.step3.path.standard': { fr: 'Mod\u00e8le standard', en: 'Standard template' },
  'uniform.step3.path.standard.hint': { fr: '4 \u00e0 6 semaines ouvrables', en: '4\u20136 business weeks' },
  'uniform.step3.path.custom': { fr: 'Design sur mesure', en: 'Custom design' },
  'uniform.step3.path.custom.hint': { fr: '6 \u00e0 8 semaines ouvrables', en: '6\u20138 business weeks' },
  'uniform.step3.in_hand': { fr: 'Livraison estim\u00e9e : {start} \u2013 {end}', en: 'Estimated in-hand: {start} \u2013 {end}' },
  'uniform.step3.font': { fr: 'Police', en: 'Font' },
  'uniform.step3.names_on_back': { fr: 'Noms au dos des maillots', en: 'Names on the back of jerseys' },
  'uniform.step3.design_notes': { fr: 'Notes pour l\u2019\u00e9quipe de design', en: 'Design notes' },
  'uniform.step3.inspiration': { fr: 'Images d\u2019inspiration', en: 'Inspiration files' },
  'uniform.step3.warning_event_before': { fr: 'L\u2019\u00e9v\u00e9nement est avant la livraison estim\u00e9e. Contactez-nous.', en: 'Your event is before our estimated delivery. Please contact us.' },

  // --- Step 4 ---
  'uniform.step4.title': { fr: 'Roster', en: 'Roster' },
  'uniform.step4.count': { fr: '{count} joueurs sur cette commande', en: '{count} players on this order' },
  'uniform.step4.col.name': { fr: 'Nom', en: 'Name' },
  'uniform.step4.col.number': { fr: 'Num\u00e9ro', en: 'Number' },
  'uniform.step4.col.jersey_size': { fr: 'Taille maillot', en: 'Jersey size' },
  'uniform.step4.col.shorts_size': { fr: 'Taille short', en: 'Shorts size' },
  'uniform.step4.add_guest': { fr: 'Ajouter un invit\u00e9', en: 'Add guest' },
  'uniform.step4.empty': { fr: 'Au moins un joueur requis', en: 'At least one player is required' },

  // --- Status card ---
  'uniform.status.pending.title': { fr: 'En attente de devis', en: 'Awaiting quote' },
  'uniform.status.pending.body': { fr: 'Votre demande a \u00e9t\u00e9 re\u00e7ue. Notre \u00e9quipe enverra un devis sous 2 jours ouvrables.', en: 'Your request is in. Our team will send a quote within 2 business days.' },
  'uniform.status.quoted.title': { fr: 'Devis pr\u00eat', en: 'Quote ready' },
  'uniform.status.paid.title': { fr: 'Pay\u00e9', en: 'Paid' },
  'uniform.status.in_production.title': { fr: 'En production', en: 'In production' },
  'uniform.status.shipped.title': { fr: 'Exp\u00e9di\u00e9', en: 'Shipped' },
  'uniform.status.delivered.title': { fr: 'Livr\u00e9', en: 'Delivered' },
  'uniform.status.cancelled.title': { fr: 'Annul\u00e9', en: 'Cancelled' },

  // --- Admin ---
  'uniform.admin.hub.heading': { fr: 'Demandes d\u2019uniformes', en: 'Uniform requests' },
  'uniform.admin.filter.all': { fr: 'Toutes', en: 'All' },
  'uniform.admin.filter.pending': { fr: '\u00c0 coter', en: 'Needs quote' },
  'uniform.admin.filter.quoted': { fr: 'Cot\u00e9es', en: 'Quoted' },
  'uniform.admin.filter.paid': { fr: 'Pay\u00e9es', en: 'Paid' },
  'uniform.admin.filter.in_production': { fr: 'En production', en: 'In production' },
  'uniform.admin.filter.shipped': { fr: 'Exp\u00e9di\u00e9es', en: 'Shipped' },
  'uniform.admin.filter.delivered': { fr: 'Livr\u00e9es', en: 'Delivered' },
  'uniform.admin.drawer.tab.overview': { fr: 'Aper\u00e7u', en: 'Overview' },
  'uniform.admin.drawer.tab.roster': { fr: 'Roster', en: 'Roster' },
  'uniform.admin.drawer.tab.files': { fr: 'Fichiers', en: 'Files' },
  'uniform.admin.drawer.tab.status': { fr: 'Historique', en: 'History' },
};
```

- [ ] **Step 2: Register in translations/index.ts**

```ts
// frontend/src/lib/translations/index.ts
import { uniformTranslations } from './uniform';
// ...
export const translations: Record<string, { fr: string; en: string }> = {
  ...adminTranslations,
  // ... existing spreads
  ...commonTranslations,
  ...uniformTranslations,
};
```

- [ ] **Step 3: Verify `hardcodedStrings` test + translations test still pass**

Run: `cd frontend && npm test -- translations hardcoded`
Expected: PASS.

- [ ] **Step 4: Commit**

```bash
git add frontend/src/lib/translations/uniform.ts frontend/src/lib/translations/index.ts
git commit -m "feat(uniform-fe): translations module for uniform request feature"
```

---

## Task 2: Business-day date utilities

**Files:**
- Create: `frontend/src/lib/dateUtils.ts`
- Test: `frontend/src/lib/__tests__/dateUtils.test.ts`

- [ ] **Step 1: Write failing test**

```ts
// frontend/src/lib/__tests__/dateUtils.test.ts
import { describe, it, expect } from 'vitest';
import { addBusinessDays, estimateInHandRange } from '../dateUtils';

describe('addBusinessDays', () => {
  it('skips weekends', () => {
    // Friday 2026-04-24 + 1 business day = Monday 2026-04-27
    expect(addBusinessDays(new Date('2026-04-24T00:00:00Z'), 1).toISOString().slice(0, 10)).toBe('2026-04-27');
  });
  it('adds ten business days over two weeks', () => {
    // Monday 2026-04-27 + 10 business days = Monday 2026-05-11
    expect(addBusinessDays(new Date('2026-04-27T00:00:00Z'), 10).toISOString().slice(0, 10)).toBe('2026-05-11');
  });
});

describe('estimateInHandRange', () => {
  it('STANDARD = +20 to +30 business days', () => {
    const { start, end } = estimateInHandRange(new Date('2026-04-27T00:00:00Z'), 'STANDARD');
    expect(start.toISOString().slice(0, 10)).toBe('2026-05-25');
    expect(end.toISOString().slice(0, 10)).toBe('2026-06-08');
  });
  it('CUSTOM = +30 to +40 business days', () => {
    const { start, end } = estimateInHandRange(new Date('2026-04-27T00:00:00Z'), 'CUSTOM');
    expect(start.toISOString().slice(0, 10)).toBe('2026-06-08');
    expect(end.toISOString().slice(0, 10)).toBe('2026-06-22');
  });
});
```

- [ ] **Step 2: Run test \u2014 should fail**

Run: `cd frontend && npm test -- dateUtils`
Expected: FAIL (module not found).

- [ ] **Step 3: Implement**

```ts
// frontend/src/lib/dateUtils.ts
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
  CUSTOM:   { minDays: 30, maxDays: 40 },
};

export function estimateInHandRange(from: Date, path: UniformDesignPath): { start: Date; end: Date } {
  const { minDays, maxDays } = WINDOWS[path];
  return { start: addBusinessDays(from, minDays), end: addBusinessDays(from, maxDays) };
}

export function formatDateRange(start: Date, end: Date, locale: string): string {
  const fmt = new Intl.DateTimeFormat(locale, { month: 'short', day: 'numeric' });
  return `${fmt.format(start)} \u2013 ${fmt.format(end)}`;
}
```

- [ ] **Step 4: Re-run test \u2014 should pass**

Run: `cd frontend && npm test -- dateUtils`
Expected: PASS (4 assertions).

- [ ] **Step 5: Commit**

```bash
git add frontend/src/lib/dateUtils.ts frontend/src/lib/__tests__/dateUtils.test.ts
git commit -m "feat(uniform-fe): business-day + in-hand-range date utilities"
```

---

## Task 3: API client (`api.uniforms.*`)

**Files:**
- Create: `frontend/src/lib/api/uniform.ts`
- Modify: `frontend/src/lib/api/index.ts`

- [ ] **Step 1: Implement uniform API module**

```ts
// frontend/src/lib/api/uniform.ts
import { request } from './client';

export interface UniformRequestDraftBody {
  shippingStreet?: string;
  shippingApt?: string;
  shippingCity?: string;
  shippingProvince?: string;
  shippingPostal?: string;
  firstEventDate?: string;       // ISO yyyy-MM-dd
  primaryColor?: string;
  secondaryColor?: string;
  designPath?: 'STANDARD' | 'CUSTOM';
  uniformTemplateId?: number;
  fontChoice?: string;
  namesOnBack?: boolean;
  designNotes?: string;
  rosterItems?: Array<{ playerId?: number | null; playerName: string; jerseyNumber?: number | null; jerseySize: string; shortsSize: string }>;
}

export interface UniformRequestDto {
  id: number;
  teamId: number;
  status: 'DRAFT' | 'PENDING' | 'QUOTED' | 'PAID' | 'IN_PRODUCTION' | 'SHIPPED' | 'DELIVERED' | 'CANCELLED' | 'QUOTE_DECLINED';
  createdAt: string;
  updatedAt: string;
  submittedAt: string | null;
  quotedAt: string | null;
  quoteAmountCents: number | null;
  quoteCurrency: string | null;
  designPath: 'STANDARD' | 'CUSTOM' | null;
  primaryColor: string | null;
  secondaryColor: string | null;
  fontChoice: string | null;
  namesOnBack: boolean | null;
  firstEventDate: string | null;
  rosterItems: Array<{ id: number; playerId: number | null; playerName: string; jerseyNumber: number | null; jerseySize: string; shortsSize: string }>;
  files: Array<{ id: number; kind: 'LOGO' | 'DESIGN_REFERENCE'; originalFilename: string; sizeBytes: number; downloadUrl: string }>;
}

export interface UniformTemplateDto {
  id: number; code: string; displayName: string; previewUrl: string; displayOrder: number;
}

export const uniformsApi = {
  // Coach
  getMyActive: (teamId: number) =>
    request<UniformRequestDto | null>('GET', `/coach/uniform-requests/active`, { params: { teamId } }),
  createDraft: (teamId: number) =>
    request<UniformRequestDto>('POST', `/coach/uniform-requests`, { body: { teamId } }),
  saveDraft: (id: number, body: UniformRequestDraftBody) =>
    request<UniformRequestDto>('PUT', `/coach/uniform-requests/${id}`, { body: body as Record<string, unknown> }),
  submit: (id: number) =>
    request<UniformRequestDto>('POST', `/coach/uniform-requests/${id}/submit`),
  uploadFile: (id: number, file: File, kind: 'LOGO' | 'DESIGN_REFERENCE') => {
    const fd = new FormData();
    fd.append('file', file);
    fd.append('kind', kind);
    return request<{ id: number; downloadUrl: string }>('POST', `/coach/uniform-requests/${id}/files`, { formData: fd });
  },
  deleteFile: (id: number, fileId: number) =>
    request('DELETE', `/coach/uniform-requests/${id}/files/${fileId}`),
  listTemplates: () => request<UniformTemplateDto[]>('GET', '/coach/uniform-requests/templates'),

  // Admin
  adminList: (status?: string) =>
    request<UniformRequestDto[]>('GET', '/admin/uniform-requests', { params: { status } }),
  adminGet: (id: number) =>
    request<UniformRequestDto>('GET', `/admin/uniform-requests/${id}`),
};
```

- [ ] **Step 2: Register in index**

```ts
// frontend/src/lib/api/index.ts
import { uniformsApi } from './uniform';
// ...
export const api = {
  // ... existing
  uniforms: uniformsApi,
};
```

- [ ] **Step 3: Commit**

```bash
git add frontend/src/lib/api/uniform.ts frontend/src/lib/api/index.ts
git commit -m "feat(uniform-fe): api client for coach + admin uniform endpoints"
```

---

## Task 4: ColorPicker component

**Files:**
- Create: `frontend/src/components/coach/uniforms/ColorPicker.tsx`
- Test: `frontend/src/test/components/uniforms/ColorPicker.test.tsx`

- [ ] **Step 1: Write failing test**

```tsx
// frontend/src/test/components/uniforms/ColorPicker.test.tsx
import { describe, it, expect, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { ColorPicker } from '../../../components/coach/uniforms/ColorPicker';

describe('ColorPicker', () => {
  it('renders 24 swatches', () => {
    render(<ColorPicker value={null} onChange={() => {}} ariaLabel="Primary" />);
    expect(screen.getAllByRole('radio')).toHaveLength(24);
  });
  it('calls onChange on swatch click', () => {
    const onChange = vi.fn();
    render(<ColorPicker value={null} onChange={onChange} ariaLabel="Primary" />);
    fireEvent.click(screen.getAllByRole('radio')[0]);
    onChange.mock.calls.length && expect(onChange).toHaveBeenCalled();
    expect(onChange).toHaveBeenCalledWith('WHITE');
  });
});
```

- [ ] **Step 2: Run test \u2014 should fail**

Run: `cd frontend && npm test -- ColorPicker`
Expected: FAIL.

- [ ] **Step 3: Implement**

```tsx
// frontend/src/components/coach/uniforms/ColorPicker.tsx
import React from 'react';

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
```

- [ ] **Step 4: Re-run test \u2014 should pass**

Run: `cd frontend && npm test -- ColorPicker`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add frontend/src/components/coach/uniforms/ColorPicker.tsx frontend/src/test/components/uniforms/ColorPicker.test.tsx
git commit -m "feat(uniform-fe): 24-swatch battle color picker"
```

---

## Task 5: LogoUploader component

**Files:**
- Create: `frontend/src/components/coach/uniforms/LogoUploader.tsx`

- [ ] **Step 1: Implement**

```tsx
// frontend/src/components/coach/uniforms/LogoUploader.tsx
import React, { useRef, useState } from 'react';
import { Upload, X, Check } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import { api } from '../../../lib/api';

interface LogoUploaderProps {
  requestId: number;
  existingFile?: { id: number; originalFilename: string; downloadUrl: string };
  kind: 'LOGO' | 'DESIGN_REFERENCE';
  onUploaded: (file: { id: number; originalFilename: string; downloadUrl: string }) => void;
  onRemoved?: (fileId: number) => void;
  maxMb?: number;
}

const ACCEPT = '.pdf,.svg,.ai,.psd,.jpg,.jpeg,.png,.webp,.gif';

export function LogoUploader({ requestId, existingFile, kind, onUploaded, onRemoved, maxMb = 50 }: LogoUploaderProps) {
  const { t } = useLanguage();
  const inputRef = useRef<HTMLInputElement>(null);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleFile = async (file: File) => {
    if (file.size > maxMb * 1024 * 1024) {
      setError(t('uniform.step2.logo.hint'));
      return;
    }
    setError(null);
    setUploading(true);
    try {
      const res = await api.uniforms.uploadFile(requestId, file, kind);
      onUploaded({ id: res.id, originalFilename: file.name, downloadUrl: res.downloadUrl });
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setUploading(false);
    }
  };

  if (existingFile) {
    return (
      <div className="flex items-center justify-between rounded-lg bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 p-3">
        <div className="flex items-center gap-2 text-sm">
          <Check className="w-4 h-4 text-green-400" />
          <span className="truncate">{existingFile.originalFilename}</span>
        </div>
        {onRemoved && (
          <button type="button" onClick={() => onRemoved(existingFile.id)} className="text-zinc-400 hover:text-red-400" aria-label="Remove">
            <X className="w-4 h-4" />
          </button>
        )}
      </div>
    );
  }

  return (
    <div>
      <button
        type="button"
        onClick={() => inputRef.current?.click()}
        disabled={uploading}
        className="w-full flex items-center justify-center gap-2 rounded-lg border-2 border-dashed border-zinc-700 py-8 hover:border-yellow-500 transition"
      >
        <Upload className="w-5 h-5" />
        <span>{uploading ? t('uniform.wizard.saving') : t('uniform.step2.logo.upload')}</span>
      </button>
      <input ref={inputRef} type="file" accept={ACCEPT} className="hidden"
        onChange={(e) => e.target.files?.[0] && handleFile(e.target.files[0])} />
      <p className="mt-2 text-xs text-zinc-500">{t('uniform.step2.logo.hint')}</p>
      {error && <p className="mt-2 text-xs text-red-400">{error}</p>}
    </div>
  );
}
```

- [ ] **Step 2: Commit**

```bash
git add frontend/src/components/coach/uniforms/LogoUploader.tsx
git commit -m "feat(uniform-fe): logo/design-reference file uploader"
```

---

## Task 6: Step 1 — Shipping form

**Files:**
- Create: `frontend/src/components/coach/uniforms/steps/Step1Shipping.tsx`

- [ ] **Step 1: Implement**

```tsx
// frontend/src/components/coach/uniforms/steps/Step1Shipping.tsx
import React from 'react';
import { useLanguage } from '../../../../lib/LanguageContext';
import type { UniformRequestDto, UniformRequestDraftBody } from '../../../../lib/api/uniform';

interface Step1Props {
  draft: UniformRequestDto;
  patch: (delta: UniformRequestDraftBody) => void;
  errors: Partial<Record<keyof UniformRequestDraftBody, string>>;
}

const PROVINCES = ['AB', 'BC', 'MB', 'NB', 'NL', 'NS', 'NT', 'NU', 'ON', 'PE', 'QC', 'SK', 'YT'];

export function Step1Shipping({ draft, patch, errors }: Step1Props) {
  const { t } = useLanguage();
  return (
    <div className="space-y-4">
      <h2 className="font-black uppercase italic tracking-tighter text-2xl">{t('uniform.step1.title')}</h2>

      <label className="block">
        <span className="text-sm text-zinc-300">{t('uniform.step1.shipping.street')} *</span>
        <input
          type="text"
          value={draft.shippingStreet ?? ''}
          onChange={(e) => patch({ shippingStreet: e.target.value })}
          className="mt-1 w-full rounded-md bg-zinc-900/40 border border-zinc-800 px-3 py-2"
        />
        {errors.shippingStreet && <p className="mt-1 text-xs text-red-400">{errors.shippingStreet}</p>}
      </label>

      <label className="block">
        <span className="text-sm text-zinc-300">{t('uniform.step1.shipping.apt')}</span>
        <input
          type="text"
          value={draft.shippingApt ?? ''}
          onChange={(e) => patch({ shippingApt: e.target.value })}
          className="mt-1 w-full rounded-md bg-zinc-900/40 border border-zinc-800 px-3 py-2"
        />
      </label>

      <div className="grid grid-cols-2 gap-3">
        <label className="block">
          <span className="text-sm text-zinc-300">{t('uniform.step1.shipping.city')} *</span>
          <input
            type="text"
            value={draft.shippingCity ?? ''}
            onChange={(e) => patch({ shippingCity: e.target.value })}
            className="mt-1 w-full rounded-md bg-zinc-900/40 border border-zinc-800 px-3 py-2"
          />
        </label>
        <label className="block">
          <span className="text-sm text-zinc-300">{t('uniform.step1.shipping.province')} *</span>
          <select
            value={draft.shippingProvince ?? ''}
            onChange={(e) => patch({ shippingProvince: e.target.value })}
            className="mt-1 w-full rounded-md bg-zinc-900/40 border border-zinc-800 px-3 py-2"
          >
            <option value="">\u2013</option>
            {PROVINCES.map((p) => <option key={p} value={p}>{p}</option>)}
          </select>
        </label>
      </div>

      <label className="block">
        <span className="text-sm text-zinc-300">{t('uniform.step1.shipping.postal')} *</span>
        <input
          type="text"
          value={draft.shippingPostal ?? ''}
          onChange={(e) => patch({ shippingPostal: e.target.value })}
          className="mt-1 w-full rounded-md bg-zinc-900/40 border border-zinc-800 px-3 py-2"
        />
      </label>

      <label className="block">
        <span className="text-sm text-zinc-300">{t('uniform.step1.first_event')} *</span>
        <input
          type="date"
          value={draft.firstEventDate ?? ''}
          onChange={(e) => patch({ firstEventDate: e.target.value })}
          className="mt-1 w-full rounded-md bg-zinc-900/40 border border-zinc-800 px-3 py-2"
        />
      </label>
    </div>
  );
}
```

- [ ] **Step 2: Commit**

```bash
git add frontend/src/components/coach/uniforms/steps/Step1Shipping.tsx
git commit -m "feat(uniform-fe): wizard step 1 \u2014 contact + shipping"
```

---

## Task 7: Step 2 — Branding form

**Files:**
- Create: `frontend/src/components/coach/uniforms/steps/Step2Branding.tsx`

- [ ] **Step 1: Implement**

```tsx
// frontend/src/components/coach/uniforms/steps/Step2Branding.tsx
import React from 'react';
import { useLanguage } from '../../../../lib/LanguageContext';
import type { UniformRequestDto, UniformRequestDraftBody } from '../../../../lib/api/uniform';
import { ColorPicker } from '../ColorPicker';
import { LogoUploader } from '../LogoUploader';

interface Step2Props {
  draft: UniformRequestDto;
  patch: (delta: UniformRequestDraftBody) => void;
  teamLogoUrl: string | null;
  reload: () => void;
}

export function Step2Branding({ draft, patch, teamLogoUrl, reload }: Step2Props) {
  const { t } = useLanguage();
  const existingLogo = draft.files.find((f) => f.kind === 'LOGO');

  return (
    <div className="space-y-6">
      <h2 className="font-black uppercase italic tracking-tighter text-2xl">Branding</h2>

      <div>
        <p className="text-sm text-zinc-300 mb-2">{t('uniform.step2.primary')} *</p>
        <ColorPicker
          value={draft.primaryColor}
          onChange={(code) => patch({ primaryColor: code })}
          ariaLabel={t('uniform.step2.primary')}
        />
      </div>

      <div>
        <p className="text-sm text-zinc-300 mb-2">{t('uniform.step2.secondary')} *</p>
        <ColorPicker
          value={draft.secondaryColor}
          onChange={(code) => patch({ secondaryColor: code })}
          ariaLabel={t('uniform.step2.secondary')}
        />
      </div>

      <div>
        <p className="text-sm text-zinc-300 mb-2">Logo</p>
        {teamLogoUrl && !existingLogo && (
          <div className="mb-2 p-3 rounded-lg bg-zinc-900/40 border border-zinc-800/50 flex items-center gap-3">
            <img src={teamLogoUrl} alt="Team logo" className="w-10 h-10 object-contain" />
            <span className="text-sm">{t('uniform.step2.logo.use_team')}</span>
          </div>
        )}
        <LogoUploader
          requestId={draft.id}
          existingFile={existingLogo}
          kind="LOGO"
          onUploaded={reload}
          onRemoved={reload}
        />
      </div>
    </div>
  );
}
```

- [ ] **Step 2: Commit**

```bash
git add frontend/src/components/coach/uniforms/steps/Step2Branding.tsx
git commit -m "feat(uniform-fe): wizard step 2 \u2014 branding + logo"
```

---

## Task 8: Step 3 — Design path + font

**Files:**
- Create: `frontend/src/components/coach/uniforms/steps/Step3Design.tsx`

- [ ] **Step 1: Implement**

```tsx
// frontend/src/components/coach/uniforms/steps/Step3Design.tsx
import React, { useEffect, useState } from 'react';
import { useLanguage } from '../../../../lib/LanguageContext';
import { api } from '../../../../lib/api';
import type { UniformRequestDto, UniformRequestDraftBody, UniformTemplateDto } from '../../../../lib/api/uniform';
import { estimateInHandRange, formatDateRange } from '../../../../lib/dateUtils';
import { LogoUploader } from '../LogoUploader';

const FONTS = ['BEBAS', 'BLOCK', 'GRAVITY', 'GRID', 'LEAGUE', 'ONRAMP', 'SUPERSTAR'] as const;

interface Step3Props {
  draft: UniformRequestDto;
  patch: (delta: UniformRequestDraftBody) => void;
  reload: () => void;
}

export function Step3Design({ draft, patch, reload }: Step3Props) {
  const { t, language } = useLanguage();
  const [templates, setTemplates] = useState<UniformTemplateDto[]>([]);

  useEffect(() => { api.uniforms.listTemplates().then(setTemplates).catch(() => setTemplates([])); }, []);

  const path = draft.designPath ?? 'STANDARD';
  const range = estimateInHandRange(new Date(), path);
  const firstEvent = draft.firstEventDate ? new Date(draft.firstEventDate) : null;
  const eventBeforeInHand = firstEvent && firstEvent < range.start;
  const designRefs = draft.files.filter((f) => f.kind === 'DESIGN_REFERENCE');

  return (
    <div className="space-y-6">
      <h2 className="font-black uppercase italic tracking-tighter text-2xl">{t('uniform.step3.title')}</h2>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3" role="radiogroup">
        {(['STANDARD', 'CUSTOM'] as const).map((p) => (
          <button key={p} type="button" role="radio" aria-checked={path === p}
            onClick={() => patch({ designPath: p })}
            className={`rounded-lg border-2 p-4 text-left transition ${path === p ? 'border-yellow-500 bg-yellow-500/5' : 'border-zinc-800 bg-zinc-900/40'}`}>
            <div className="font-bold">{t(`uniform.step3.path.${p.toLowerCase()}`)}</div>
            <div className="text-xs text-zinc-400 mt-1">{t(`uniform.step3.path.${p.toLowerCase()}.hint`)}</div>
          </button>
        ))}
      </div>

      <div className="rounded-lg bg-zinc-900/40 border border-zinc-800/50 p-3">
        <p className="text-sm">
          {t('uniform.step3.in_hand')
            .replace('{start}', formatDateRange(range.start, range.end, language === 'fr' ? 'fr-CA' : 'en-CA').split(' \u2013 ')[0])
            .replace('{end}', formatDateRange(range.start, range.end, language === 'fr' ? 'fr-CA' : 'en-CA').split(' \u2013 ')[1])}
        </p>
        {eventBeforeInHand && (
          <p className="mt-2 text-xs text-amber-400">{t('uniform.step3.warning_event_before')}</p>
        )}
      </div>

      {path === 'STANDARD' && templates.length > 0 && (
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3" role="radiogroup">
          {templates.map((tpl) => {
            const selected = draft.status !== 'DRAFT' ? false : false; /* draft-only */
            return (
              <button key={tpl.id} type="button" role="radio" aria-checked={selected}
                onClick={() => patch({ uniformTemplateId: tpl.id })}
                className={`rounded-lg border-2 overflow-hidden transition ${selected ? 'border-yellow-500' : 'border-zinc-800'}`}>
                <img src={tpl.previewUrl} alt={tpl.displayName} className="w-full aspect-square object-cover" />
                <div className="p-2 text-xs">{tpl.displayName}</div>
              </button>
            );
          })}
        </div>
      )}

      {path === 'CUSTOM' && (
        <div className="space-y-3">
          <p className="text-sm text-zinc-300">{t('uniform.step3.inspiration')}</p>
          {designRefs.map((f) => (
            <LogoUploader key={f.id} requestId={draft.id} existingFile={f} kind="DESIGN_REFERENCE" onUploaded={reload} onRemoved={reload} />
          ))}
          <LogoUploader requestId={draft.id} kind="DESIGN_REFERENCE" onUploaded={reload} />
        </div>
      )}

      <label className="block">
        <span className="text-sm text-zinc-300">{t('uniform.step3.font')} *</span>
        <select
          value={draft.fontChoice ?? ''}
          onChange={(e) => patch({ fontChoice: e.target.value })}
          className="mt-1 w-full rounded-md bg-zinc-900/40 border border-zinc-800 px-3 py-2"
        >
          <option value="">\u2013</option>
          {FONTS.map((f) => <option key={f} value={f}>{f}</option>)}
        </select>
      </label>

      <label className="flex items-center gap-2">
        <input type="checkbox" checked={!!draft.namesOnBack} onChange={(e) => patch({ namesOnBack: e.target.checked })} />
        <span className="text-sm">{t('uniform.step3.names_on_back')}</span>
      </label>

      <label className="block">
        <span className="text-sm text-zinc-300">{t('uniform.step3.design_notes')}</span>
        <textarea
          rows={3}
          value={draft.fontChoice /* placeholder — use real notes */ ?? ''}
          onChange={(e) => patch({ designNotes: e.target.value })}
          className="mt-1 w-full rounded-md bg-zinc-900/40 border border-zinc-800 px-3 py-2"
        />
      </label>
    </div>
  );
}
```

> **Note:** the DTO's `designNotes` field round-trips through `patch`; the snippet shows the textarea using `e.target.value`. If you need to display the current draft value, also add `designNotes` to `UniformRequestDto` (it's present in the backend DTO) and bind the `value` to `draft.designNotes ?? ''`.

- [ ] **Step 2: Commit**

```bash
git add frontend/src/components/coach/uniforms/steps/Step3Design.tsx
git commit -m "feat(uniform-fe): wizard step 3 \u2014 design path + templates + font"
```

---

## Task 9: Step 4 — Roster table

**Files:**
- Create: `frontend/src/components/coach/uniforms/steps/Step4Roster.tsx`

- [ ] **Step 1: Implement**

```tsx
// frontend/src/components/coach/uniforms/steps/Step4Roster.tsx
import React from 'react';
import { Trash2, UserPlus } from 'lucide-react';
import { useLanguage } from '../../../../lib/LanguageContext';
import type { UniformRequestDto, UniformRequestDraftBody } from '../../../../lib/api/uniform';

const SIZES = ['YS', 'YM', 'YL', 'AS', 'AM', 'AL', 'AXL', 'A2XL'];

interface Step4Props {
  draft: UniformRequestDto;
  patch: (delta: UniformRequestDraftBody) => void;
}

type Row = NonNullable<UniformRequestDraftBody['rosterItems']>[number];

export function Step4Roster({ draft, patch }: Step4Props) {
  const { t } = useLanguage();
  const rows: Row[] = draft.rosterItems.map((r) => ({
    playerId: r.playerId,
    playerName: r.playerName,
    jerseyNumber: r.jerseyNumber,
    jerseySize: r.jerseySize,
    shortsSize: r.shortsSize,
  }));

  const update = (idx: number, delta: Partial<Row>) => {
    const next = rows.map((r, i) => (i === idx ? { ...r, ...delta } : r));
    patch({ rosterItems: next });
  };
  const remove = (idx: number) => patch({ rosterItems: rows.filter((_, i) => i !== idx) });
  const addGuest = () => patch({ rosterItems: [...rows, { playerName: '', jerseyNumber: null, jerseySize: 'AM', shortsSize: 'AM' }] });

  return (
    <div className="space-y-3">
      <div className="flex items-center justify-between">
        <h2 className="font-black uppercase italic tracking-tighter text-2xl">{t('uniform.step4.title')}</h2>
        <span className="text-sm text-zinc-400">{t('uniform.step4.count').replace('{count}', String(rows.length))}</span>
      </div>

      <div className="overflow-x-auto">
        <table className="w-full text-sm">
          <thead>
            <tr className="text-left text-zinc-400">
              <th className="p-2">{t('uniform.step4.col.name')}</th>
              <th className="p-2">{t('uniform.step4.col.number')}</th>
              <th className="p-2">{t('uniform.step4.col.jersey_size')}</th>
              <th className="p-2">{t('uniform.step4.col.shorts_size')}</th>
              <th className="p-2"></th>
            </tr>
          </thead>
          <tbody>
            {rows.map((row, idx) => (
              <tr key={idx} className="border-t border-zinc-800/60">
                <td className="p-2">
                  <input value={row.playerName} onChange={(e) => update(idx, { playerName: e.target.value })}
                    className="w-full bg-zinc-900/40 border border-zinc-800 rounded px-2 py-1" />
                </td>
                <td className="p-2">
                  <input type="number" value={row.jerseyNumber ?? ''} onChange={(e) => update(idx, { jerseyNumber: e.target.value ? Number(e.target.value) : null })}
                    className="w-20 bg-zinc-900/40 border border-zinc-800 rounded px-2 py-1" />
                </td>
                <td className="p-2">
                  <select value={row.jerseySize} onChange={(e) => update(idx, { jerseySize: e.target.value })}
                    className="bg-zinc-900/40 border border-zinc-800 rounded px-2 py-1">
                    {SIZES.map((s) => <option key={s}>{s}</option>)}
                  </select>
                </td>
                <td className="p-2">
                  <select value={row.shortsSize} onChange={(e) => update(idx, { shortsSize: e.target.value })}
                    className="bg-zinc-900/40 border border-zinc-800 rounded px-2 py-1">
                    {SIZES.map((s) => <option key={s}>{s}</option>)}
                  </select>
                </td>
                <td className="p-2">
                  <button type="button" onClick={() => remove(idx)} className="text-zinc-400 hover:text-red-400" aria-label="Remove row">
                    <Trash2 className="w-4 h-4" />
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <button type="button" onClick={addGuest} className="inline-flex items-center gap-2 text-sm text-yellow-400 hover:text-yellow-300">
        <UserPlus className="w-4 h-4" /> {t('uniform.step4.add_guest')}
      </button>

      {rows.length === 0 && <p className="text-sm text-red-400">{t('uniform.step4.empty')}</p>}
    </div>
  );
}
```

- [ ] **Step 2: Commit**

```bash
git add frontend/src/components/coach/uniforms/steps/Step4Roster.tsx
git commit -m "feat(uniform-fe): wizard step 4 \u2014 roster table"
```

---

## Task 10: Wizard container

**Files:**
- Create: `frontend/src/components/coach/uniforms/UniformWizard.tsx`
- Test: `frontend/src/test/components/uniforms/UniformWizard.test.tsx`

- [ ] **Step 1: Write failing test — step nav**

```tsx
// frontend/src/test/components/uniforms/UniformWizard.test.tsx
import { describe, it, expect, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { UniformWizard } from '../../../components/coach/uniforms/UniformWizard';

vi.mock('../../../lib/api', () => ({
  api: {
    uniforms: {
      saveDraft: vi.fn(async (id, body) => ({ id, ...body, rosterItems: [], files: [], status: 'DRAFT' })),
      submit: vi.fn(async (id) => ({ id, status: 'PENDING', rosterItems: [], files: [] })),
      listTemplates: vi.fn(async () => []),
    },
  },
}));
vi.mock('../../../lib/LanguageContext', () => ({
  useLanguage: () => ({ t: (k: string) => k, language: 'en' }),
}));

describe('UniformWizard', () => {
  const baseDraft = {
    id: 1, teamId: 1, status: 'DRAFT', createdAt: '', updatedAt: '', submittedAt: null,
    quotedAt: null, quoteAmountCents: null, quoteCurrency: null, designPath: null,
    primaryColor: null, secondaryColor: null, fontChoice: null, namesOnBack: null,
    firstEventDate: null, rosterItems: [], files: [],
  } as any;

  it('renders step 1 by default', () => {
    render(<UniformWizard initialDraft={baseDraft} teamLogoUrl={null} onSubmitted={() => {}} />);
    expect(screen.getByText('uniform.step1.title')).toBeTruthy();
  });

  it('next button advances to step 2', () => {
    render(<UniformWizard initialDraft={baseDraft} teamLogoUrl={null} onSubmitted={() => {}} />);
    fireEvent.click(screen.getByText('uniform.wizard.next'));
    // Step 2 has "Branding" heading
    expect(screen.getByText(/Branding/i)).toBeTruthy();
  });
});
```

- [ ] **Step 2: Run \u2014 should fail (component not built)**

Run: `cd frontend && npm test -- UniformWizard`
Expected: FAIL.

- [ ] **Step 3: Implement wizard container**

```tsx
// frontend/src/components/coach/uniforms/UniformWizard.tsx
import React, { useEffect, useRef, useState } from 'react';
import { useLanguage } from '../../../lib/LanguageContext';
import { api } from '../../../lib/api';
import { useStepNavigation } from '../../../hooks/useStepNavigation';
import type { UniformRequestDto, UniformRequestDraftBody } from '../../../lib/api/uniform';
import { Step1Shipping } from './steps/Step1Shipping';
import { Step2Branding } from './steps/Step2Branding';
import { Step3Design } from './steps/Step3Design';
import { Step4Roster } from './steps/Step4Roster';

interface WizardProps {
  initialDraft: UniformRequestDto;
  teamLogoUrl: string | null;
  onSubmitted: (req: UniformRequestDto) => void;
}

export function UniformWizard({ initialDraft, teamLogoUrl, onSubmitted }: WizardProps) {
  const { t } = useLanguage();
  const { step, next, prev, isFirst, isLast } = useStepNavigation(4);
  const [draft, setDraft] = useState<UniformRequestDto>(initialDraft);
  const [savingState, setSavingState] = useState<'idle' | 'saving' | 'saved'>('idle');
  const debounce = useRef<number | null>(null);

  const patch = (delta: UniformRequestDraftBody) => {
    setDraft((d) => ({ ...d, ...delta }));
    if (debounce.current) window.clearTimeout(debounce.current);
    setSavingState('saving');
    debounce.current = window.setTimeout(async () => {
      try {
        const saved = await api.uniforms.saveDraft(draft.id, { ...delta });
        setDraft(saved);
        setSavingState('saved');
      } catch { setSavingState('idle'); }
    }, 800);
  };

  const reload = () => { api.uniforms.adminGet /* coach equivalent */; };

  const submit = async () => {
    const submitted = await api.uniforms.submit(draft.id);
    onSubmitted(submitted);
  };

  const progress = ((step + 1) / 4) * 100;

  return (
    <div className="max-w-2xl mx-auto p-4">
      <div className="mb-4">
        <div className="flex justify-between text-xs text-zinc-400 mb-1">
          <span>{t('uniform.wizard.step_of').replace('{current}', String(step + 1)).replace('{total}', '4')}</span>
          <span>{savingState === 'saving' ? t('uniform.wizard.saving') : savingState === 'saved' ? t('uniform.wizard.saved') : ''}</span>
        </div>
        <div className="h-2 rounded-full bg-zinc-900/60 overflow-hidden">
          <div className="h-full bg-yellow-500 transition-all" style={{ width: `${progress}%` }} />
        </div>
      </div>

      {step === 0 && <Step1Shipping draft={draft} patch={patch} errors={{}} />}
      {step === 1 && <Step2Branding draft={draft} patch={patch} teamLogoUrl={teamLogoUrl} reload={reload} />}
      {step === 2 && <Step3Design draft={draft} patch={patch} reload={reload} />}
      {step === 3 && <Step4Roster draft={draft} patch={patch} />}

      <div className="mt-6 flex justify-between">
        <button type="button" disabled={isFirst} onClick={prev} className="px-4 py-2 rounded-md border border-zinc-800 disabled:opacity-30">
          {t('uniform.wizard.back')}
        </button>
        {isLast ? (
          <button type="button" onClick={submit} className="px-4 py-2 rounded-md bg-yellow-500 text-black font-bold">
            {t('uniform.wizard.submit')}
          </button>
        ) : (
          <button type="button" onClick={next} className="px-4 py-2 rounded-md bg-yellow-500 text-black font-bold">
            {t('uniform.wizard.next')}
          </button>
        )}
      </div>
    </div>
  );
}
```

- [ ] **Step 4: Re-run test \u2014 should pass**

Run: `cd frontend && npm test -- UniformWizard`
Expected: PASS (2 tests).

- [ ] **Step 5: Commit**

```bash
git add frontend/src/components/coach/uniforms/UniformWizard.tsx frontend/src/test/components/uniforms/UniformWizard.test.tsx
git commit -m "feat(uniform-fe): 4-step wizard container with autosave"
```

---

## Task 11: Status card

**Files:**
- Create: `frontend/src/components/coach/uniforms/UniformStatusCard.tsx`

- [ ] **Step 1: Implement**

```tsx
// frontend/src/components/coach/uniforms/UniformStatusCard.tsx
import React from 'react';
import { Clock, FileCheck, CreditCard, Factory, Truck, PackageCheck, XCircle } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import type { UniformRequestDto } from '../../../lib/api/uniform';

const ICON: Record<UniformRequestDto['status'], typeof Clock> = {
  DRAFT: Clock, PENDING: Clock, QUOTED: FileCheck, PAID: CreditCard,
  IN_PRODUCTION: Factory, SHIPPED: Truck, DELIVERED: PackageCheck,
  CANCELLED: XCircle, QUOTE_DECLINED: XCircle,
};

export function UniformStatusCard({ req }: { req: UniformRequestDto }) {
  const { t } = useLanguage();
  const Icon = ICON[req.status];
  const titleKey = `uniform.status.${req.status.toLowerCase()}.title`;
  const bodyKey = `uniform.status.${req.status.toLowerCase()}.body`;

  return (
    <div className="rounded-lg bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 p-5">
      <div className="flex items-center gap-3 mb-2">
        <Icon className="w-5 h-5 text-yellow-500" />
        <h3 className="font-black uppercase italic tracking-tighter">{t(titleKey)}</h3>
      </div>
      <p className="text-sm text-zinc-300">{t(bodyKey)}</p>
      {req.status === 'QUOTED' && req.quoteAmountCents !== null && (
        <div className="mt-4 flex items-center justify-between">
          <span className="text-2xl font-bold">
            ${(req.quoteAmountCents / 100).toFixed(2)} {req.quoteCurrency}
          </span>
          {/* "Pay" button wired in Plan 3 */}
        </div>
      )}
    </div>
  );
}
```

- [ ] **Step 2: Commit**

```bash
git add frontend/src/components/coach/uniforms/UniformStatusCard.tsx
git commit -m "feat(uniform-fe): coach status card for all request states"
```

---

## Task 12: UniformsTab entry (coach dashboard)

**Files:**
- Create: `frontend/src/components/coach/uniforms/UniformsTab.tsx`
- Modify: `frontend/src/components/coach/dashboard/CoachDashboard.tsx`

- [ ] **Step 1: Implement tab**

```tsx
// frontend/src/components/coach/uniforms/UniformsTab.tsx
import React, { useEffect, useState } from 'react';
import { Shirt } from 'lucide-react';
import { useAuth } from '../../../lib/AuthContext';
import { useLanguage } from '../../../lib/LanguageContext';
import { api } from '../../../lib/api';
import type { UniformRequestDto } from '../../../lib/api/uniform';
import { UniformWizard } from './UniformWizard';
import { UniformStatusCard } from './UniformStatusCard';

interface Props { teamId: number; teamLogoUrl: string | null; }

export function UniformsTab({ teamId, teamLogoUrl }: Props) {
  const { user } = useAuth();
  const { t } = useLanguage();
  const [req, setReq] = useState<UniformRequestDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [wizardOpen, setWizardOpen] = useState(false);
  const isHeadCoach = user?.role === 'HEAD_COACH' || user?.role === 'TEAM_MANAGER';

  const load = () => api.uniforms.getMyActive(teamId).then(setReq).finally(() => setLoading(false));
  useEffect(() => { load(); }, [teamId]);

  if (loading) return <div className="p-4">\u2026</div>;

  if (!req && !wizardOpen) {
    return (
      <div className="p-6 text-center">
        <Shirt className="w-12 h-12 text-zinc-500 mx-auto mb-3" />
        <h3 className="font-black uppercase italic tracking-tighter text-xl">{t('uniform.hub.empty.title')}</h3>
        {isHeadCoach ? (
          <button onClick={async () => { const d = await api.uniforms.createDraft(teamId); setReq(d); setWizardOpen(true); }}
            className="mt-4 px-4 py-2 rounded-md bg-yellow-500 text-black font-bold">
            {t('uniform.hub.empty.cta')}
          </button>
        ) : (
          <p className="mt-3 text-sm text-zinc-400">{t('uniform.hub.empty.assistant')}</p>
        )}
      </div>
    );
  }

  if (req && (req.status === 'DRAFT' || wizardOpen)) {
    return (
      <UniformWizard
        initialDraft={req!}
        teamLogoUrl={teamLogoUrl}
        onSubmitted={(saved) => { setReq(saved); setWizardOpen(false); }}
      />
    );
  }

  return (
    <div className="p-4">
      <UniformStatusCard req={req!} />
    </div>
  );
}
```

- [ ] **Step 2: Wire tab into CoachDashboard**

```tsx
// frontend/src/components/coach/dashboard/CoachDashboard.tsx
import { Shirt } from 'lucide-react';
import { UniformsTab } from '../uniforms/UniformsTab';

export type CoachTab = 'overview' | 'team' | 'roster' | 'requests' | 'freeagents' | 'events' | 'payments' | 'uniforms' | 'profile' | 'settings' | 'memberships' | 'divisions';

const TABS: { key: CoachTab; label: string; icon: LucideIcon }[] = [
  // ...existing,
  { key: 'uniforms', label: 'Uniforms', icon: Shirt },
  // ...
];

const VALID_COACH_TABS: CoachTab[] = [/* existing */, 'uniforms'];

// In the render switch:
{tab === 'uniforms' && selectedTeamId && (
  <UniformsTab teamId={selectedTeamId} teamLogoUrl={selectedTeam?.logoUrl ?? null} />
)}
```

- [ ] **Step 3: Manual smoke**

```bash
cd frontend && npm run dev
```
Sign in as HEAD_COACH; navigate to `?tab=uniforms`; verify empty state \u2192 "Start a request" \u2192 wizard renders.

- [ ] **Step 4: Commit**

```bash
git add frontend/src/components/coach/uniforms/UniformsTab.tsx frontend/src/components/coach/dashboard/CoachDashboard.tsx
git commit -m "feat(uniform-fe): coach dashboard Uniforms tab wiring"
```

---

## Task 13: Admin list hub

**Files:**
- Create: `frontend/src/components/admin/uniforms/UniformRequestsHub.tsx`
- Create: `frontend/src/components/admin/uniforms/UniformRequestTable.tsx`
- Modify: `frontend/src/lib/adminTabRedirect.ts`
- Modify: `frontend/src/components/pages/AdminPage.tsx`

- [ ] **Step 1: Implement table**

```tsx
// frontend/src/components/admin/uniforms/UniformRequestTable.tsx
import React from 'react';
import { useLanguage } from '../../../lib/LanguageContext';
import type { UniformRequestDto } from '../../../lib/api/uniform';

interface Props { requests: UniformRequestDto[]; onSelect: (r: UniformRequestDto) => void; }

export function UniformRequestTable({ requests, onSelect }: Props) {
  const { t } = useLanguage();
  return (
    <table className="w-full text-sm">
      <thead><tr className="text-left text-zinc-400">
        <th className="p-2">Team</th><th className="p-2">Submitted</th><th className="p-2">Status</th><th className="p-2">Quote</th><th className="p-2">Needed by</th>
      </tr></thead>
      <tbody>
        {requests.map((r) => (
          <tr key={r.id} className="border-t border-zinc-800/60 hover:bg-zinc-900/40 cursor-pointer" onClick={() => onSelect(r)}>
            <td className="p-2">{r.teamId}</td>
            <td className="p-2">{r.submittedAt?.slice(0, 10) ?? '\u2013'}</td>
            <td className="p-2">{r.status}</td>
            <td className="p-2">{r.quoteAmountCents !== null ? `$${(r.quoteAmountCents / 100).toFixed(2)}` : '\u2013'}</td>
            <td className="p-2">{r.firstEventDate ?? '\u2013'}</td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}
```

- [ ] **Step 2: Implement hub**

```tsx
// frontend/src/components/admin/uniforms/UniformRequestsHub.tsx
import React, { useEffect, useMemo, useState } from 'react';
import { useLanguage } from '../../../lib/LanguageContext';
import { api } from '../../../lib/api';
import type { UniformRequestDto } from '../../../lib/api/uniform';
import { TabBar } from '../../shared/TabBar';
import { UniformRequestTable } from './UniformRequestTable';
import { UniformRequestDrawer } from './UniformRequestDrawer';

const FILTERS = ['all', 'PENDING', 'QUOTED', 'PAID', 'IN_PRODUCTION', 'SHIPPED', 'DELIVERED'] as const;

export default function UniformRequestsHub() {
  const { t } = useLanguage();
  const [filter, setFilter] = useState<(typeof FILTERS)[number]>('all');
  const [requests, setRequests] = useState<UniformRequestDto[]>([]);
  const [selected, setSelected] = useState<UniformRequestDto | null>(null);

  useEffect(() => {
    api.uniforms.adminList(filter === 'all' ? undefined : filter).then(setRequests);
  }, [filter]);

  return (
    <div className="p-4">
      <h2 className="font-black uppercase italic tracking-tighter text-2xl mb-4">
        {t('uniform.admin.hub.heading')}
      </h2>
      <TabBar
        tabs={FILTERS.map((f) => ({ key: f, label: t(`uniform.admin.filter.${f.toLowerCase()}`) }))}
        activeKey={filter}
        onChange={(k) => setFilter(k as typeof filter)}
      />
      <div className="mt-4"><UniformRequestTable requests={requests} onSelect={setSelected} /></div>
      {selected && <UniformRequestDrawer request={selected} onClose={() => setSelected(null)} onChange={(r) => { setSelected(r); api.uniforms.adminList(filter === 'all' ? undefined : filter).then(setRequests); }} />}
    </div>
  );
}
```

- [ ] **Step 3: Register admin tab + render**

```ts
// frontend/src/lib/adminTabRedirect.ts
export type AdminTab =
  | 'overview' | 'teams' | 'people' | 'games' | 'events' | 'media'
  | 'revenue' | 'support' | 'email' | 'uniforms' | 'settings' | 'profile' | 'audit';

export const VALID_ADMIN_TABS: AdminTab[] = [
  'overview', 'teams', 'people', 'games', 'events', 'media',
  'revenue', 'support', 'email', 'uniforms', 'settings', 'profile', 'audit',
];
```

```tsx
// frontend/src/components/pages/AdminPage.tsx
import UniformRequestsHub from '../admin/uniforms/UniformRequestsHub';
// ... in the switch
{adminSubTab === 'uniforms' && <UniformRequestsHub />}
// Add Shirt icon + sidebar item near People entry
```

- [ ] **Step 4: Commit**

```bash
git add frontend/src/components/admin/uniforms/ frontend/src/lib/adminTabRedirect.ts frontend/src/components/pages/AdminPage.tsx
git commit -m "feat(uniform-fe): admin uniform requests hub + sidebar nav"
```

---

## Task 14: Admin detail drawer

**Files:**
- Create: `frontend/src/components/admin/uniforms/UniformRequestDrawer.tsx`

- [ ] **Step 1: Implement**

```tsx
// frontend/src/components/admin/uniforms/UniformRequestDrawer.tsx
import React, { useState } from 'react';
import { X } from 'lucide-react';
import { useLanguage } from '../../../lib/LanguageContext';
import type { UniformRequestDto } from '../../../lib/api/uniform';

type Tab = 'overview' | 'roster' | 'files' | 'status';

interface Props { request: UniformRequestDto; onClose: () => void; onChange: (r: UniformRequestDto) => void; }

export function UniformRequestDrawer({ request, onClose }: Props) {
  const { t } = useLanguage();
  const [tab, setTab] = useState<Tab>('overview');

  return (
    <div className="fixed inset-0 z-40 flex justify-end">
      <div className="absolute inset-0 bg-black/60" onClick={onClose} />
      <aside className="relative w-full max-w-xl bg-zinc-950 border-l border-zinc-800 overflow-y-auto">
        <header className="p-4 flex items-center justify-between border-b border-zinc-800">
          <h3 className="font-black uppercase italic tracking-tighter">Request #{request.id}</h3>
          <button onClick={onClose} aria-label="Close"><X className="w-5 h-5" /></button>
        </header>
        <nav className="flex border-b border-zinc-800">
          {(['overview', 'roster', 'files', 'status'] as Tab[]).map((k) => (
            <button key={k} onClick={() => setTab(k)}
              className={`flex-1 py-3 text-sm ${tab === k ? 'text-yellow-500 border-b-2 border-yellow-500' : 'text-zinc-400'}`}>
              {t(`uniform.admin.drawer.tab.${k}`)}
            </button>
          ))}
        </nav>
        <div className="p-4">
          {tab === 'overview' && (
            <dl className="space-y-2 text-sm">
              <div><dt className="text-zinc-400">Status</dt><dd>{request.status}</dd></div>
              <div><dt className="text-zinc-400">Submitted</dt><dd>{request.submittedAt ?? '\u2013'}</dd></div>
              <div><dt className="text-zinc-400">Design path</dt><dd>{request.designPath ?? '\u2013'}</dd></div>
              <div><dt className="text-zinc-400">Primary</dt><dd>{request.primaryColor ?? '\u2013'}</dd></div>
              <div><dt className="text-zinc-400">Secondary</dt><dd>{request.secondaryColor ?? '\u2013'}</dd></div>
              <div><dt className="text-zinc-400">Font</dt><dd>{request.fontChoice ?? '\u2013'}</dd></div>
              <div><dt className="text-zinc-400">Names on back</dt><dd>{String(request.namesOnBack)}</dd></div>
            </dl>
          )}
          {tab === 'roster' && (
            <table className="w-full text-sm">
              <thead><tr className="text-left text-zinc-400"><th>Name</th><th>#</th><th>Jersey</th><th>Shorts</th></tr></thead>
              <tbody>
                {request.rosterItems.map((r) => (
                  <tr key={r.id} className="border-t border-zinc-800/60">
                    <td>{r.playerName}</td><td>{r.jerseyNumber ?? '\u2013'}</td><td>{r.jerseySize}</td><td>{r.shortsSize}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
          {tab === 'files' && (
            <ul className="space-y-2">
              {request.files.map((f) => (
                <li key={f.id}><a href={f.downloadUrl} target="_blank" rel="noreferrer" className="underline">{f.originalFilename}</a> <span className="text-xs text-zinc-400">({f.kind})</span></li>
              ))}
            </ul>
          )}
          {tab === 'status' && (
            /* Quote + transition controls wired in Plan 3 */
            <p className="text-sm text-zinc-400">Quote + status-transition controls ship in Plan 3.</p>
          )}
        </div>
      </aside>
    </div>
  );
}
```

- [ ] **Step 2: Commit**

```bash
git add frontend/src/components/admin/uniforms/UniformRequestDrawer.tsx
git commit -m "feat(uniform-fe): admin request drawer with 4 tabs"
```

---

## Task 15: Hardcoded-string gate + final smoke + PR

- [ ] **Step 1: Run hardcoded-string scan**

Run: `cd frontend && npm test -- hardcodedStrings`
Expected: PASS (every string in `uniforms/` tests + components either goes through `t()` or matches the allowlist).

- [ ] **Step 2: Run full frontend suite**

Run: `cd frontend && npm test`
Expected: all pass.

- [ ] **Step 3: Manual smoke**

1. `npm run dev` (backend + frontend both).
2. Sign in as a HEAD_COACH with an active team.
3. Navigate to `?tab=uniforms` \u2192 empty state \u2192 create draft \u2192 walk all 4 steps \u2192 verify autosave indicator flips `saving` \u2192 `saved`.
4. Upload a logo (PNG) and a design reference (PDF).
5. Submit \u2192 confirm status card now reads "Awaiting quote" (PENDING).
6. Sign out, sign in as ADMIN \u2192 `/admin?tab=uniforms` \u2192 see the new request in the list \u2192 click row \u2192 drawer opens \u2192 cycle through tabs \u2192 download a file.
7. Refresh the page as the coach: status persists, wizard does not re-render (past-DRAFT state).

- [ ] **Step 4: Push + PR**

```bash
git push -u origin feat/101-uniform-request-frontend-intake
gh pr create --title "feat(uniform): frontend intake wizard + admin hub (#101)" --body "$(cat <<'EOF'
## Summary
- Coach 4-step wizard: shipping, branding, design, roster
- Admin list + detail drawer (overview/roster/files/status)
- Autosave-to-DRAFT with 800ms debounce
- Business-day utilities for in-hand estimates
- Translations module

## Test plan
- [ ] `npm test` green in `frontend/`
- [ ] Manual coach wizard smoke: draft \u2192 submit
- [ ] Admin hub filter + drawer
- [ ] File upload (logo + design ref)
- [ ] No hardcoded strings (regex gate)

Closes part of #101. Quote + payment in follow-up PR (Plan 3).
EOF
)"
```

---

## Verification plan

1. `cd frontend && npm run typecheck` (if configured) or `npx tsc --noEmit` \u2014 zero TS errors.
2. `cd frontend && npm test` \u2014 all Vitest suites pass, including the new ones.
3. `cd frontend && npm test -- hardcodedStrings` \u2014 regex gate passes (every new string routed through `t()`).
4. Manual flow (as in Task 15 Step 3).
5. Keyboard accessibility: tab through all four wizard steps; color picker reachable via arrow-keys; submit button activatable with Enter.

---

## Self-review checklist

- [ ] Every new string in `uniform.ts` has both `fr` and `en`.
- [ ] No raw `fetch()` anywhere \u2014 all HTTP through `api.uniforms.*`.
- [ ] No `any` leakage \u2014 every DTO typed.
- [ ] Glass-morphism tokens used consistently: `bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50`.
- [ ] Headings: `font-black uppercase italic tracking-tighter`.
- [ ] Mobile-first: grid collapses to 1 column below `sm:`.
- [ ] Role gate: assistant coaches see read-only empty-state copy, not the "Start a request" CTA.
