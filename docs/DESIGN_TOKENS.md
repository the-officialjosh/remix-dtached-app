# Design Tokens — Dtached Design System

## Overview

Dtached uses **Tailwind CSS v4** with a dark-first design language. The visual identity is athletic, bold, and high-contrast — gold/yellow on dark backgrounds. These tokens document the actual colors and patterns used across the codebase.

**Styling approach**: Tailwind utility classes. Custom theme values defined in `frontend/src/index.css` via `@theme`.

## Brand Colors

### Primary — Gold/Yellow

The signature Dtached color. Used for CTAs, highlights, and brand moments.

```
yellow-400: #f6d806    ← Primary CTA buttons, key highlights
yellow-500: #f6d806    ← Primary brand color
yellow-500/10          ← Subtle backgrounds, badges
yellow-500/20          ← Borders, dividers
```

**Usage in Tailwind:**
```html
<!-- ✅ CORRECT — CTA button -->
<button class="bg-yellow-500 text-black font-black uppercase tracking-widest rounded-2xl
               hover:bg-yellow-400 shadow-[0_0_60px_rgba(234,179,8,0.25)]">
  Register Now
</button>

<!-- ✅ CORRECT — subtle badge -->
<span class="bg-yellow-500/10 text-yellow-500 border-yellow-500/20">Elite</span>
```

### Custom Theme Overrides

Defined in `frontend/src/index.css`:

```css
@theme {
  --color-yellow-400: #f6d806;
  --color-yellow-500: #f6d806;
  --color-yellow-600: #f6d806;
}
```

> [!NOTE]
> All yellow shades (50–950) are now set to a proper gold gradient scale. The brand values at 400/500/600 remain `#f6d806`; lighter and darker shades form a coherent palette.

## Accent Colors

Each section/feature uses a signature accent for visual variety:

| Accent     | Tailwind Class  | Used For                          |
| ---------- | --------------- | --------------------------------- |
| **Cyan**   | `cyan-400/500`  | Teams, scouting, venue info       |
| **Green**  | `green-400/500` | Schedule, events, active states   |
| **Purple** | `purple-400/500`| Media, photos, 14U division       |
| **Pink**   | `pink-400/500`  | Videos, cities, social            |
| **Red**    | `red-400/500`   | Live streaming, multi-cam         |
| **Orange** | `orange-400/500`| Replays, highlights, stats        |
| **Amber**  | `amber-400/500` | Secondary gold, film, warmth      |
| **Blue**   | `blue-400/500`  | Stats, data, informational        |

### Accent Pattern

Each accent follows the same opacity pattern:

```html
<!-- Icon/text color -->  text-cyan-400
<!-- Background -->       bg-cyan-500/10
<!-- Border -->           border-cyan-500/20
<!-- Glow gradient -->    from-cyan-500 to-blue-400
```

## Background System (Dark-First)

```
zinc-950     ← Page background (darkest)
zinc-900     ← Card backgrounds, sections
zinc-800     ← Elevated cards, inputs
zinc-800/50  ← Semi-transparent overlays
zinc-700     ← Borders, dividers
```

### Radial Gradient Overlays

Pages use subtle radial gradients for atmosphere:

```html
<!-- Page atmosphere pattern -->
<div class="absolute inset-0 bg-[radial-gradient(ellipse_at_top,_rgba(34,197,94,0.07),_transparent_55%)]" />
<div class="absolute inset-0 bg-[radial-gradient(ellipse_at_bottom_left,_rgba(234,179,8,0.04),_transparent_50%)]" />
```

## Text Colors

```
white        ← Primary text on dark backgrounds
zinc-100     ← Slightly softer primary text
zinc-300     ← Secondary text, descriptions
zinc-400     ← Tertiary text, metadata, timestamps
zinc-500     ← Muted text, placeholders
black        ← Text on yellow/gold buttons
```

## Typography

The compact text scale in `frontend/src/index.css` keeps labels consistent across dashboards. At a 16px root, `text-2xs`, `text-3xs`, `text-4xs` and `text-5xs` correspond to 11, 10, 9 and 8 pixels respectively. Reserve the smallest sizes for short badges. Use the regular scale for body text.

Use `text-on-accent` on solid accent backgrounds and `bg-content-heading` with an opacity modifier for theme-aware overlays. `rounded-panel` supplies the 1.25rem panel radius. Use the standard spacing scale for touch targets, including `min-h-9` (36px) and `min-h-11` (44px).

### Font Stack

Uses Tailwind defaults (Inter-based system font stack).

### Weight Scale

| Weight          | Tailwind Class      | Use Case                        |
| --------------- | ------------------- | ------------------------------- |
| Regular (400)   | `font-normal`       | Body text                       |
| Medium (500)    | `font-medium`       | Labels, nav items               |
| Semibold (600)  | `font-semibold`     | Section headings, card titles   |
| Bold (700)      | `font-bold`         | Page titles, emphasis           |
| Black (900)     | `font-black`        | CTAs, hero text, buttons        |

### CTA Button Typography

CTAs use a distinct uppercase, wide-tracked style:

```html
<button class="font-black uppercase tracking-widest text-xs">
  Register Now
</button>
```

## Spacing

Follow Tailwind's default spacing scale. Most common values used:

| Token   | Value | Common Use                    |
| ------- | ----- | ----------------------------- |
| `p-3`   | 12px  | Compact card padding          |
| `p-4`   | 16px  | Standard card padding         |
| `p-6`   | 24px  | Section padding               |
| `p-8`   | 32px  | Page section spacing          |
| `p-10`  | 40px  | CTA button horizontal padding |
| `gap-3` | 12px  | Grid gaps                     |
| `gap-4` | 16px  | Standard gaps                 |
| `gap-6` | 24px  | Section gaps                  |

## Border Radius

| Token         | Value  | Use Case                    |
| ------------- | ------ | --------------------------- |
| `rounded-lg`  | 8px    | Tags, small badges          |
| `rounded-xl`  | 12px   | Cards, inputs, small buttons|
| `rounded-2xl` | 16px   | CTA buttons, large cards    |
| `rounded-3xl` | 24px   | Feature cards               |

## Shadows & Glows

### Standard Shadows

Use Tailwind shadow utilities for elevation.

### Brand Glow Effect

CTA buttons use a gold glow for emphasis:

```html
<!-- Gold glow -->
shadow-[0_0_60px_rgba(234,179,8,0.25)]
hover:shadow-[0_0_80px_rgba(234,179,8,0.4)]

<!-- Subtle gold ambient -->
shadow-[0_0_40px_rgba(234,179,8,0.2)]
```

## Animation Patterns

### Gradient Animation (Player Cards)

```css
@keyframes shimmer {
  0%, 100% { background-position: 0% 50%; }
  50% { background-position: 100% 50%; }
}
```

### Interaction States

```html
<!-- Standard hover pattern -->
hover:scale-[1.02] transition-all

<!-- Card hover -->
hover:border-zinc-600 transition-colors
```

## Common Mistakes

```html
<!-- ❌ WRONG — hardcoded colors -->
<div style="background: #1a1a1a; color: #f6d806;">

<!-- ✅ CORRECT — Tailwind classes -->
<div class="bg-zinc-900 text-yellow-500">

<!-- ❌ WRONG — inconsistent accent pattern -->
<span class="text-green-600 bg-green-200">Active</span>

<!-- ✅ CORRECT — dark-mode consistent accent -->
<span class="text-green-400 bg-green-500/10 border border-green-500/20">Active</span>

<!-- ❌ WRONG — light theme assumptions -->
<div class="bg-white text-gray-900">

<!-- ✅ CORRECT — dark-first -->
<div class="bg-zinc-900 text-white">
```
