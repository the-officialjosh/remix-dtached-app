/**
 * W10b — CI regex gate preventing new unwrapped user-visible strings.
 *
 * Scans `frontend/src/components/pages/`, `frontend/src/components/admin/`,
 * and `frontend/src/components/layout/` (excluding test files) for:
 *   - Literal placeholder="..." attributes
 *   - Literal aria-label="..." attributes
 *   - Literal title="..." attributes
 *   - Bare JSX text children starting with a capital letter
 *
 * Every match MUST be wrapped with `t('namespace.key')` from `useLanguage()`.
 * To add a permitted exception, extend `ALLOWLIST_STRINGS` or
 * `ALLOWLIST_FILES` with a narrow justification comment.
 */
import { describe, it, expect } from 'vitest';
import { readdirSync, readFileSync, statSync } from 'node:fs';
import { join, relative } from 'node:path';

const ROOT = join(__dirname, '..', '..', 'components');
const SCAN_DIRS = [
  join(ROOT, 'pages'),
  join(ROOT, 'admin'),
  join(ROOT, 'layout'),
];

/**
 * Short one-word words and technical tokens that are fine to leave unwrapped.
 * Keep this list small and justified.
 */
const ALLOWLIST_STRINGS = new Set<string>([
  // Common short UI verbs that appear identically in FR/EN — safe fallbacks
  'Loading', 'Error', 'Retry', 'Save', 'Cancel', 'Submit', 'Close',
  'Yes', 'No', 'Next', 'Back', 'Done', 'None', 'Edit', 'Delete',
  'Remove', 'Create', 'Add', 'Send', 'Open',
]);

/**
 * Files we explicitly skip from the scan.
 * Narrow exception: tests, story files, and generated files go here.
 */
const ALLOWLIST_FILES: RegExp[] = [
  /\.test\.tsx?$/,
  /__tests__/,
];

function walk(dir: string, acc: string[] = []): string[] {
  for (const ent of readdirSync(dir)) {
    const p = join(dir, ent);
    const st = statSync(p);
    if (st.isDirectory()) {
      walk(p, acc);
    } else if (/\.tsx?$/.test(ent) && !ALLOWLIST_FILES.some(rx => rx.test(p))) {
      acc.push(p);
    }
  }
  return acc;
}

interface Offense {
  file: string;
  line: number;
  kind: 'placeholder' | 'aria-label' | 'title' | 'jsx-text';
  text: string;
}

function scan(file: string): Offense[] {
  const src = readFileSync(file, 'utf8');
  const offenses: Offense[] = [];
  const rel = relative(join(__dirname, '..', '..', '..'), file);

  // Attribute matchers — ignore dynamic { ... } values
  const attrRxs: Array<[Offense['kind'], RegExp]> = [
    ['placeholder', /placeholder="([^{][^"]+)"/g],
    ['aria-label', /aria-label="([^{][^"]+)"/g],
    ['title', /title="([^{][^"]+)"/g],
  ];
  for (const [kind, rx] of attrRxs) {
    let m: RegExpExecArray | null;
    while ((m = rx.exec(src))) {
      const text = m[1];
      if (ALLOWLIST_STRINGS.has(text)) continue;
      offenses.push({
        file: rel,
        line: src.slice(0, m.index).split('\n').length,
        kind,
        text,
      });
    }
  }

  // Bare JSX text children of 4+ chars starting with a capital letter.
  // Deliberately narrow: only flag capitalized multi-char strings with no punctuation,
  // which catches English labels like "Head Coach", "Notifications".
  const jsxRx = />([A-Z][A-Za-z][A-Za-z \-'&]{3,})</g;
  let m: RegExpExecArray | null;
  while ((m = jsxRx.exec(src))) {
    const text = m[1].trim();
    if (ALLOWLIST_STRINGS.has(text)) continue;
    offenses.push({
      file: rel,
      line: src.slice(0, m.index).split('\n').length,
      kind: 'jsx-text',
      text,
    });
  }
  return offenses;
}

describe('W10b — no unwrapped user-visible strings in components/pages, components/admin, components/layout', () => {
  const allOffenses: Offense[] = [];
  for (const dir of SCAN_DIRS) {
    for (const f of walk(dir)) allOffenses.push(...scan(f));
  }

  it('placeholder attributes must use t()', () => {
    const bad = allOffenses.filter(o => o.kind === 'placeholder');
    expect(
      bad,
      bad.map(o => `${o.file}:${o.line} placeholder="${o.text}"`).join('\n') || undefined,
    ).toEqual([]);
  });

  it('aria-label attributes must use t()', () => {
    const bad = allOffenses.filter(o => o.kind === 'aria-label');
    expect(
      bad,
      bad.map(o => `${o.file}:${o.line} aria-label="${o.text}"`).join('\n') || undefined,
    ).toEqual([]);
  });

  it('title attributes must use t()', () => {
    const bad = allOffenses.filter(o => o.kind === 'title');
    expect(
      bad,
      bad.map(o => `${o.file}:${o.line} title="${o.text}"`).join('\n') || undefined,
    ).toEqual([]);
  });

  it('bare JSX capitalized text children must use t()', () => {
    const bad = allOffenses.filter(o => o.kind === 'jsx-text');
    expect(
      bad,
      bad.map(o => `${o.file}:${o.line} >${o.text}<`).join('\n') || undefined,
    ).toEqual([]);
  });
});
