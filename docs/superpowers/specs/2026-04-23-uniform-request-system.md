# Uniform Request System — Design Spec

**Issue:** [#101](https://github.com/the-officialjosh/remix-dtached-app/issues/101) — feat: uniform request system
**Status:** Design approved, ready for implementation plan.
**Date:** 2026-04-23

---

## Context

Head coaches currently order team uniforms off-platform (email/phone/DMs), with no audit trail, duplicate data entry, and no payment integration. Issue #101 has been deferred pending form design; the founder has now signed off on the design direction.

Goal: a self-service, in-platform uniform request flow that (1) reuses player/team/coach data already in Dtached, (2) routes spec submissions to admin with a clean dashboard + factory-ready exports, and (3) plugs into the existing Stripe checkout stack via a per-request quote, so payment happens inside Dtached rather than offline.

References informing the design:
- D7on7 Wix form (existing supplier): source pasted in-conversation.
- Battle Uniforms `/uniforms-7v7` 4-step wizard: scraped to `.firecrawl/battle-full.md` in a prior worktree.

---

## Plain-English Summary (for stakeholder review)

A new "Uniforms" tile on the coach dashboard. Coach walks through 4 steps: shipping + dates, team colors + logo, design path (Standard = pick from 8 templates / Custom = upload inspiration), roster (auto-prefilled from the team). No price shown.

Admin gets a notification, opens the request, types in a quote, clicks "Send to coach." Coach gets an email with the quote, pays via Stripe inside Dtached. Once paid, admin walks the request through In Production → Shipped → Delivered. Coach sees every status change; receipt is on their profile.

Admin gets: a filterable request list, one-click factory PDF, roster CSV export, audit trail of every status change, and a "submit on behalf" action for phone-in requests.

**Out of scope (v1):** automatic pricing, automated refunds, carrier tracking integration.

---

## Architecture at a glance

- **New bounded context:** `com.dtached.uniform.*` mirroring the existing module layout (`api/controller`, `application/service`, `domain/entity`, `domain/enums`, `infrastructure/repository`, `infrastructure/email`).
- **Payment integration:** new `UniformRequestCheckoutStrategy` plugs into [CheckoutOrchestrator.java](backend/src/main/java/com/dtached/payment/application/checkout/CheckoutOrchestrator.java) — dynamic per-request amount (reads `UniformRequest.quote_amount_cents`), unlike existing fixed-`PricingTier` strategies.
- **File storage:** extends [StorageService.java](backend/src/main/java/com/dtached/media/application/service/StorageService.java) — adds a design-upload MIME set (PDF, SVG, AI, PSD + existing image types) and 50 MB cap, distinct from the existing 10 MB image-only config.
- **Email:** reuses the `@TransactionalEventListener(AFTER_COMMIT)` + `@Async` + `@Retry` pattern from `TeamEmailListener`.
- **Status flow:** `DRAFT → PENDING → QUOTED → PAID → IN_PRODUCTION → SHIPPED → DELIVERED` + side-exits `CANCELLED`, `QUOTE_DECLINED`.

---

## Data model (Flyway migration, PostgreSQL-only)

### New tables

**`uniform_requests`**
- `id` (uuid, PK), `team_id` (FK), `submitted_by_user_id` (FK, nullable until SUBMITTED)
- `status` (enum text), `needed_by_date`, `first_event_date`
- `shipping_street`, `shipping_apt`, `shipping_city`, `shipping_province`, `shipping_postal`
- `design_path` (`STANDARD` / `CUSTOM`), `uniform_template_id` (FK nullable — set when Standard)
- `primary_color`, `secondary_color` (named color from shared palette; overrides Team defaults if set)
- `logo_override_url` (nullable — if present, used instead of Team.logo_url)
- `font_choice`, `names_on_back` (bool)
- `design_notes` (text)
- `quote_amount_cents` (nullable, set by admin), `quote_currency` (default CAD), `quote_notes`, `quoted_at`, `quoted_by_user_id`
- `payment_id` (FK → existing `payments` table, nullable)
- Timestamps + soft-delete (inherits `SoftDeletableEntity`).

**`uniform_request_files`** — `id`, `uniform_request_id`, `kind` (`LOGO` / `DESIGN_REFERENCE`), `storage_key`, `original_filename`, `size_bytes`, `mime_type`, `uploaded_at`.

**`uniform_request_roster_items`** — snapshot at submit time (not a live join, so later roster edits don't mutate the order): `id`, `uniform_request_id`, `player_id` (nullable for guests), `player_name`, `jersey_number`, `jersey_size`, `shorts_size`.

**`uniform_request_status_events`** — audit trail: `id`, `uniform_request_id`, `from_status`, `to_status`, `changed_by_user_id`, `note`, `created_at`. Best-effort insert in try/catch so audit failures never roll back the caller's transaction (per CLAUDE.md).

**`uniform_templates`** — admin-seeded design library: `id`, `code` (e.g. `STANDARD_A`), `display_name`, `preview_url`, `display_order`, `active`. Seeded with 8 rows; preview PNGs uploaded by admin post-deploy. System tolerates zero active templates (wizard shows "Templates coming soon — pick Custom for now").

### Team table additions
- `primary_color`, `secondary_color` (nullable strings, 24-color palette). Prefill requests; coach can override per-request without mutating Team.

---

## Coach-facing wizard (mobile-first, 4 steps)

Entry: "Uniforms" card on coach dashboard. HEAD_COACH-only CTA; assistants see read-only active request. Progress bar 25/50/75/100%. Headings use `font-black uppercase italic` + glass-morphism per project style. Autosave to DRAFT debounced 800ms.

- **Step 1 — Contact & shipping.** Read-only header summary (coach name, email, phone, team, age group) from profile. Inputs: shipping address (street/apt/city/province/postal), first-event date.
- **Step 2 — Team branding.** Primary + secondary color pickers (24-color palette, prefilled from Team). Logo: "Use team logo" (if `Team.logo_url` exists) or upload one file (PDF/AI/SVG/PSD/JPG/PNG/WebP, 50 MB cap).
- **Step 3 — Design path.** Radio: **Standard** (grid of 8 template thumbnails from `uniform_templates`; 4–6 business weeks; live "estimated in-hand: [today+20 biz days] – [today+30 biz days]") / **Custom** (multi-file design-inspiration upload + design notes textarea; 6–8 business weeks; estimate updates accordingly). Common fields: font (7 options from Battle list), names-on-back toggle. Non-blocking warning if first-event date < earliest in-hand.
- **Step 4 — Roster.** Auto-populated table from current players (`Player.name`, `Player.number`, `Player.jerseySize`, `Player.shortsSize`). Each row editable + removable. "+ Add guest" for off-roster. Min 1, soft cap 50. Header shows "[N] players on this order." No bulk-quantity fallback (roster is variable-size).

Submit: validates required fields client-side + server-side; snapshots roster into `uniform_request_roster_items`; DRAFT → PENDING; fires email to `info@dtachedsports.com`.

**Coach dashboard status states:** DRAFT ("Resume") / PENDING ("Awaiting quote") / QUOTED ("Quote ready: $XXX" → opens quote screen with "Pay via Stripe" + "Decline / request changes") / PAID (shows production ETA) / IN_PRODUCTION / SHIPPED / DELIVERED (with optional admin note/tracking link).

**Coach profile** gets a Uniforms line-item: cost, paid/unpaid badge, Stripe receipt link.

---

## Admin workflow

**New page `/admin/uniforms`** — modeled on [PeopleHub.tsx](frontend/src/components/admin/people/PeopleHub.tsx).
- Status-filter tabs (All / Pending — needs quote / Quoted / Paid / In Production / Shipped / Delivered / Cancelled).
- Table: Team · Coach · Submitted · Status · Quote amount · Payment status · Needed-by · actions.
- Pending count badge in admin nav.

**Detail drawer** — same pattern as `PersonDetailDrawer`, tabs:
- **Overview** — spec fields (read-only once submitted). Actions: "Generate factory PDF," "Download roster CSV."
- **Roster** — snapshot table.
- **Files** — logo + design references with presigned download URLs (7-day TTL).
- **Quote** — amount input (cents), breakdown-notes textarea, "Send quote" transitions PENDING → QUOTED + emails coach. Quotes revisable while in QUOTED.
- **Status & history** — timeline of events. Admin advances PAID → IN_PRODUCTION → SHIPPED → DELIVERED + can CANCEL at any time. QUOTED → PAID is automatic via `PaymentFulfilled` listener.

**Admin submit-on-behalf:** action on the team admin page opens the same wizard prefilled for the selected team; `submitted_by_user_id` = admin.

---

## Payment integration

- New class `UniformRequestCheckoutStrategy implements CheckoutStrategy` in `com.dtached.payment.application.checkout`. Amount comes from `UniformRequest.quote_amount_cents` (not from `PricingTier`). Metadata attached to the Stripe session references `uniform_request_id`.
- New domain-event listener on `PaymentFulfilled`: when the payment's target is a uniform request, transition QUOTED → PAID, fire emails to admin + coach.
- Refunds: manual via Stripe dashboard + admin sets CANCELLED (audit note). No automated refund path in v1.

---

## Files, notifications, exports

**File storage** — extend `StorageService`:
- Add a `DESIGN_UPLOAD` MIME set: existing image set + `application/pdf`, `image/svg+xml`, `application/postscript` (AI), `application/vnd.adobe.photoshop` (PSD).
- 50 MB cap for design uploads (separate from 10 MB image cap; existing image validation unchanged).
- Key layout: `uniform-requests/{requestId}/logo/{uuid}.{ext}`, `uniform-requests/{requestId}/design-ref/{uuid}.{ext}`.

**Email (Postmark via existing `EmailService`)** — AFTER_COMMIT listener pattern:
- PENDING → `info@dtachedsports.com`
- QUOTED → coach
- PAID → admin + coach
- SHIPPED / DELIVERED → coach
- CANCELLED / QUOTE_DECLINED → admin

**Factory PDF** — OpenPDF (Apache-2 licensed, small footprint). Endpoint `GET /api/admin/uniform-requests/{id}/factory-pdf` → `application/pdf`. One-page layout: team + contact, dates, colors (with swatches), design path + template ref or inspiration-file list, font, names-on-back, roster table.

**Roster CSV** — endpoint `GET /api/admin/uniform-requests/{id}/roster.csv` → `text/csv`. Columns: name, number, jersey_size, shorts_size.

**Translations** — new `frontend/src/lib/translations/uniform.ts` following the per-feature convention in [translations/index.ts](frontend/src/lib/translations/index.ts). FR default + EN fallback per project rules.

**Business-day utility** — new `frontend/src/lib/dateUtils.ts` (`addBusinessDays`, `estimateInHandRange`) + backend `UniformTimelineService`. Skip Sat/Sun; `skipCanadianHolidays` flag present but false in v1.

---

## Critical files (create / modify)

### New
- `backend/src/main/resources/db/migration/V<N>__uniform_request_tables.sql`
- `backend/src/main/java/com/dtached/uniform/` (full module: entities, repos, services, controllers, DTOs, mappers, status machine)
- `backend/src/main/java/com/dtached/payment/application/checkout/UniformRequestCheckoutStrategy.java`
- `backend/src/main/java/com/dtached/uniform/infrastructure/email/UniformEmailListener.java`
- `backend/src/main/java/com/dtached/uniform/application/service/UniformFactoryPdfService.java`
- `backend/src/main/java/com/dtached/uniform/application/service/UniformTimelineService.java`
- `frontend/src/pages/coach/UniformRequest/` (wizard + dashboard card + quote screen)
- `frontend/src/pages/admin/Uniforms/` (list + detail drawer + quote tab)
- `frontend/src/lib/translations/uniform.ts`
- `frontend/src/lib/dateUtils.ts`

### Modify
- [Team.java](backend/src/main/java/com/dtached/team/domain/entity/Team.java) — add `primary_color`, `secondary_color`
- [StorageService.java](backend/src/main/java/com/dtached/media/application/service/StorageService.java) — design-upload MIME set + 50 MB cap
- [CheckoutOrchestrator.java](backend/src/main/java/com/dtached/payment/application/checkout/CheckoutOrchestrator.java) — register new strategy
- `PaymentFulfillmentService` / `CheckoutCompleted` event consumers — add uniform-request branch
- [translations/index.ts](frontend/src/lib/translations/index.ts) — register `uniform` module
- Coach dashboard — add Uniforms card
- Admin nav — add Uniforms link + pending-count badge

### Reuse (no changes)
- `CheckoutStrategy`, `StripeSessionGateway`, `Payment` entity, `PaymentFulfilled` event
- `EmailService`, `@TransactionalEventListener(AFTER_COMMIT)` + `@Async` + `@Retry` pattern from `TeamEmailListener`
- `RequestStatus` enum concept from `team/domain/enums/RequestStatus.java` (new dedicated enum for uniform)
- `useStepNavigation`, `useAsyncData`, `useToast` hooks
- `PersonDetailDrawer` drawer/tab pattern

---

## Verification plan

1. **Migration:** run `mvn spring-boot:run` locally against a fresh DB; confirm new tables + FK constraints + Team columns. Roll back via a test Flyway repair to verify idempotency.
2. **Backend unit:** `@DataJpaTest` for every custom `@Query` on uniform repos (per CLAUDE.md), assert JOIN FETCH with `Hibernate.isInitialized`. Service-layer tests with Mockito cover status transitions + guard rails (e.g., can't QUOTED → PAID without payment listener).
3. **Payment flow:** write `UniformRequestCheckoutStrategyTest` mirroring [TeamEntryCheckoutStrategyTest.java](backend/src/test/java/com/dtached/payment/application/checkout/TeamEntryCheckoutStrategyTest.java). Integration test: seed a QUOTED request, call orchestrator, assert Stripe session created with correct amount + metadata, simulate webhook → request is PAID.
4. **E2E frontend:** Vitest component tests for wizard steps (autosave debouncing, step nav gating, roster auto-prefill). Admin list filter + quote submission tests.
5. **Manual smoke (preview server):**
   - Sign in as HEAD_COACH → submit wizard → verify DRAFT autosave → resume → submit → admin receives email.
   - Sign in as admin → enter quote → coach receives email → pay via Stripe test mode → request transitions to PAID → admin walks to DELIVERED.
   - Submit-on-behalf from admin console.
   - Generate factory PDF + CSV export; open PDF, inspect CSV.
   - Verify coach dashboard + profile show correct state at each transition.
6. **i18n:** CI regex gate (already in repo) should pass — every user-facing string routes through `t()`.
7. **Accessibility:** wizard progresses via keyboard; color picker has accessible labels; PDF download button has `aria-label`.

---

## Implementation staging

Though this is one spec, recommend three sequential PRs (per granular-commits preference) to keep review tractable:

1. **PR 1 — Intake pipeline.** Migration, entities/repos/services, coach wizard (all 4 steps), admin list + detail drawer (no quote tab), email on PENDING, file uploads. Gets the request spec flowing end-to-end without money.
2. **PR 2 — Quote & payment.** `UniformRequestCheckoutStrategy`, quote tab, coach quote-review screen, `PaymentFulfilled` listener, related emails, Stripe test-mode validation.
3. **PR 3 — Exports & polish.** Factory PDF, roster CSV, admin pending-count badge, coach profile line-item, templates seed script, status badge in admin nav.

Each PR: own issue, own branch, ~60s between merges (CI concurrency), verify branch exists before push.
