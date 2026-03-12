# Dtached Custom ESLint Rules

Custom ESLint rules that enforce the Dtached steering guidelines automatically.

## Rules Overview

| Rule                                   | Severity | Steering Reference     | Description                                              |
| -------------------------------------- | -------- | ---------------------- | -------------------------------------------------------- |
| `dtached/no-hardcoded-colors`          | error    | #design-tokens-usage   | Blocks hardcoded colors in Tailwind and inline styles     |
| `dtached/no-arbitrary-design-values`   | warn     | #design-tokens-usage   | Blocks arbitrary Tailwind values like `p-[24px]`         |
| `dtached/no-react-router`             | error    | #frontend-agent        | Bans react-router and Remix routing imports               |

## Additional Enforced Rules

### Code Quality (#code-standards)

- `@typescript-eslint/no-explicit-any: error` — No `any` types
- `no-console: [error, { allow: ['warn'] }]` — No console.log or console.error in new code
- `no-var: error` — Use const/let
- `eqeqeq: always` — Strict equality

### Performance (#performance-requirements)

- `max-lines: 400` — Max file length (Dtached has some large page components)
- `complexity: 15` — Cyclomatic complexity limit

## Rule Details

### dtached/no-hardcoded-colors

Blocks hardcoded colors in Tailwind classes and inline styles. Dtached uses a dark-first design system.

```jsx
// ❌ Wrong — light mode assumptions
<div className="bg-white text-gray-900">

// ❌ Wrong — inline style colors
<div style={{ color: '#f6d806' }}>

// ✅ Correct — Tailwind dark-first
<div className="bg-zinc-900 text-white">

// ✅ Correct — Tailwind accent pattern
<span className="text-yellow-500 bg-yellow-500/10">
```

### dtached/no-arbitrary-design-values

Blocks arbitrary Tailwind values for spacing, font sizes, and radius.

**Exceptions** (allowed):
- Gold glow shadows: `shadow-[0_0_60px_rgba(234,179,8,0.25)]`
- Atmospheric gradients: `bg-[radial-gradient(...)]`

## File Overrides

| Files                    | Relaxed Rules                           |
| ------------------------ | --------------------------------------- |
| `*.test.ts`, `*.spec.ts` | max-lines                              |
| `App.tsx`                | max-lines (main routing file, ~385 lines) |
| `translations.ts`       | max-lines (all i18n strings, ~66k)      |
| `apiService.ts`         | max-lines (API client, ~14k)            |

## Adding New Rules

1. Create rule file in `eslint/rules/`
2. Import in ESLint config
3. Add to `dtached` plugin rules object
4. Document in this README

### dtached/no-react-router

Bans all imports from `react-router`, `react-router-dom`, and `@remix-run/*`. Dtached uses tab-based routing.

```jsx
// ❌ Wrong — no React Router
import { useNavigate } from 'react-router-dom';
import { Link } from 'react-router-dom';

// ✅ Correct — use setActiveTab
const setActiveTab = useCallback((tab: string) => {
  setActiveTabRaw(tab);
  window.history.pushState({ tab }, '', TAB_TO_PATH[tab]);
}, []);
```
