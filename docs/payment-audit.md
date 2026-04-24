# Payment System Audit — Current State

> Living reference for Group I (Payments & Subscriptions). Captures the
> production state of Stripe checkout, webhook settlement, refund flow, the
> `Payment` / `PricingTier` tables, and the admin RevenuePanel UI as of
> feat/tournament-v2.
>
> **Scope:** audit only — no schema changes, no behavior changes. Gaps and
> inconsistencies surfaced here are tracked as separate issues in Group I.

## 1. Schema

### `payments`

Declared in [V8](../backend/src/main/resources/db/migration/V8__payments_and_pricing.sql)
with refinements in V45/V47/V51/V61/V67/V70. JPA entity:
[Payment.java](../backend/src/main/java/com/dtached/payment/domain/entity/Payment.java).

| Column                       | Type          | Nullable | Notes                                           |
| ---------------------------- | ------------- | -------- | ----------------------------------------------- |
| `id`                         | `BIGSERIAL`   | no       | PK                                              |
| `user_id`                    | `BIGINT`      | no       | FK → `users.id`; the payer                      |
| `player_id`                  | `BIGINT`      | yes      | FK → `players.id`; set for PLAYER_CARD_*        |
| `team_id`                    | `BIGINT`      | yes      | FK → `teams.id`; set for TEAM_ENTRY / bulk      |
| `pricing_tier_id`            | `BIGINT`      | yes      | FK → `pricing_tiers.id`; see §2                 |
| `stripe_session_id`          | `VARCHAR`     | yes      | Stripe checkout session; **unique** per V47     |
| `stripe_payment_intent_id`   | `VARCHAR`     | yes      | Set post-settlement; used for refunds           |
| `amount_cents`               | `INTEGER`     | no       |                                                 |
| `currency`                   | `VARCHAR(3)`  | no       | Default `'CAD'`                                 |
| `status`                     | `VARCHAR(30)` | no       | See state machine §4; default `'PENDING'`       |
| `payment_type`               | `VARCHAR(30)` | no       | Enum-ish; see §3                                |
| `description`                | `TEXT`        | yes      |                                                 |
| `event_registration_id`      | `BIGINT`      | yes      | FK-like (not enforced) → `event_registrations`  |
| `new_package_id`             | `BIGINT`      | yes      | **V61** — target pkg for PACKAGE_UPGRADE        |
| `created_at`                 | `TIMESTAMP`   | no       | Set by `CreationTimestamp`                      |
| `completed_at`               | `TIMESTAMP`   | yes      | Stamped by `Payment.markPaid()`                 |
| `refunded_at`                | `TIMESTAMP`   | yes      | **V70** — stamped by `Payment.refund(reason)`   |
| `refund_reason`              | `VARCHAR(255)`| yes      | **V70** — captured at full-refund time          |
| `deleted_at`                 | `TIMESTAMP`   | yes      | Soft-delete via `SoftDeletableEntity`           |

**Indices:**
- `idx_payments_user_id` (V67)
- `idx_payments_team_id` (V67)
- `idx_payments_status` (V47)
- `idx_payments_stripe_session` — **partial UNIQUE** on `stripe_session_id WHERE NOT NULL` (V47). Guards webhook idempotency.

> There is **no unique constraint on `stripe_payment_intent_id`**. Idempotency
> is enforced via `stripe_session_id`. If a single session emits multiple
> payments (bulk checkout), they share a session id — orchestrator splits
> them by row id, keyed off `findAllByStripeSessionId` with a pessimistic
> write lock (see [PaymentRepository.java:24](../backend/src/main/java/com/dtached/payment/infrastructure/repository/PaymentRepository.java)).

### `pricing_tiers`

Declared in V8, trimmed by [V51](../backend/src/main/resources/db/migration/V51__remove_legacy_pricing_tiers.sql)
which deleted the `FREE` and `TEAM_ENTRY` seeds. **Only `PLAYER_CARD` remains.**
Team entry fees now come from `event_packages.price_cents` per-event, not this
table. Entity: [PricingTier.java](../backend/src/main/java/com/dtached/payment/domain/entity/PricingTier.java).

| Column         | Type          | Notes                                 |
| -------------- | ------------- | ------------------------------------- |
| `id`           | `BIGSERIAL`   | PK                                    |
| `name`         | `VARCHAR(50)` | **unique**; live value: `PLAYER_CARD` |
| `description`  | `TEXT`        |                                       |
| `price_cents`  | `INTEGER`     | `999` for PLAYER_CARD                 |
| `currency`     | `VARCHAR(3)`  | `CAD`                                 |
| `is_active`    | `BOOLEAN`     | defaults TRUE                         |
| `created_at`   | `TIMESTAMP`   |                                       |

### V45 — flat team pricing overhaul

Not a `payments` column change, but semantically part of this subsystem:
V45 added `event_packages.scope` (`TEAM` / `PLAYER`) and
`event_registrations.{package_id, payment_status}`. Team tournament fees are
**per-event-package**, not per-slot. `payment_status` is the registration-side
mirror; fulfillment gateway writes `PAID` / `REFUNDED` via
`RegistrationFulfillment` intents (RFC C1 #330).

## 2. Payment types

`payment_type VARCHAR(30)` is a string enum. Lived values driven by
`CheckoutIntent` variants and the settle-path `targetIdFor` switch:

| Value                   | Created by                                 | Target column             |
| ----------------------- | ------------------------------------------ | ------------------------- |
| `PLAYER_CARD_SELF`      | `CheckoutIntent.PlayerCardSelf`            | `player_id`               |
| `PLAYER_CARD_BY_COACH`  | `CheckoutIntent.PlayerCardByCoach`         | `player_id`               |
| `TEAM_ENTRY`            | `CheckoutIntent.TeamEntry`                 | `event_registration_id`   |
| `PACKAGE_UPGRADE`       | `CheckoutIntent.PackageUpgrade`            | `event_registration_id` + `new_package_id` |
| `UNIFORM_REQUEST`       | `CheckoutIntent.UniformRequestPayment`     | `UniformRequest.payment_id` back-ref |
| `PLAYER_EVENT_ENTRY`    | Deprecated (endpoint returns 400)          | `event_registration_id`   |

Bulk coach checkouts expand to one row per line item (cards + registrations)
sharing `stripe_session_id`.

## 3. State machine

`Payment.status` is a narrow string-typed state machine. Valid values seen in
behavior methods and webhook handlers: `PENDING`, `COMPLETED`,
`PARTIALLY_REFUNDED`, `REFUNDED`, `DISPUTED`.

```
                   markPaid()          refund(reason)
       ┌───────┐  ─────────────▶ ┌───────────┐ ─────────────▶ ┌──────────┐
       │PENDING│                 │ COMPLETED │                │ REFUNDED │
       └───────┘                 └───────────┘                └──────────┘
           │                          │                            ▲
           │  abandoned cleanup       │  partial refund            │
           │  (scheduled job)         │  (setStatus direct)        │
           ▼                          ▼                            │
       ┌────────────┐         ┌────────────────────┐               │
       │ (deleted)  │         │ PARTIALLY_REFUNDED │ ──── full ────┘
       └────────────┘         └────────────────────┘
                                         │
                                         ▼
                              ┌────────────┐
                              │  DISPUTED  │  (from charge.dispute.created)
                              └────────────┘
```

**Entity-enforced transitions** (see [Payment.java:99-141](../backend/src/main/java/com/dtached/payment/domain/entity/Payment.java)):

- `markPaid()` — requires `status == PENDING`; stamps `status = COMPLETED`, `completedAt = now()`.
- `refund(reason)` — requires `status == COMPLETED`, non-blank reason; stamps `status = REFUNDED`, `refundedAt = now()`, `refundReason = reason`.

**Non-entity transitions** (direct `setStatus`, callers own the invariant):

- `PARTIALLY_REFUNDED` — set directly in `PaymentService.refundPayment` and
  the `charge.refunded` webhook when the refund amount is less than the
  charge amount. Partial refund keeps a residual balance claimable.
- `DISPUTED` — set from the `charge.dispute.created` webhook via
  `PaymentFulfillmentService.handleDisputeCreated`.

## 4. Stripe webhook flow

Handler: `POST /api/payments/webhook` (permitAll).
Controller: [PaymentController.java:187-204](../backend/src/main/java/com/dtached/payment/api/controller/PaymentController.java).
Service: [PaymentFulfillmentService.java](../backend/src/main/java/com/dtached/payment/application/service/PaymentFulfillmentService.java).

### Idempotency

1. **Signature verification** via `Webhook.constructEvent(payload, sigHeader, webhookSecret)`.
   Bad signature → 403 `"Invalid signature"`. Missing header → 403.
2. **Session-keyed lookup:** on `checkout.session.completed`, orchestrator
   calls `findAllByStripeSessionId(sessionId)` with `PESSIMISTIC_WRITE` lock
   (see `PaymentRepository.findAllByStripeSessionId`). Re-delivery sees
   rows already in `COMPLETED` and the orchestrator's settle loop skips them.
3. **Refund idempotency:** `handleChargeRefunded` early-returns if the row
   is already `REFUNDED`. `handleDisputeCreated` always re-writes `DISPUTED`
   — not currently idempotent but harmless (same terminal state). See I.10
   for the test.

### Events consumed

| Stripe event              | Handler                                           | Side-effects                                                                                        |
| ------------------------- | ------------------------------------------------- | --------------------------------------------------------------------------------------------------- |
| `checkout.session.completed` | `orchestrator.settle(session)`                  | Per-row `Payment.markPaid()`, per-row strategy `settle()` (registration mutation), publish events   |
| `charge.refunded`         | `handleChargeRefunded(charge)`                    | `Payment.refund(...)` or `setStatus('PARTIALLY_REFUNDED')`; emit `RegistrationFulfillment.Refunded` |
| `charge.dispute.created`  | `handleDisputeCreated(dispute)`                   | `setStatus('DISPUTED')`; audit log; no automatic refund                                             |
| (other types)             | logged at DEBUG, dropped                          |                                                                                                     |

### Downstream fanout (RFC B1 #328)

On successful settlement the service publishes:

- `PaymentFulfilled` (one per payment row) — receipt emails, in-app notifications, audit rows.
- `CheckoutCompleted` (one per Stripe session) — bulk-receipt rendering; aggregates `totalAmountCents` across rows (#350).

Listeners bind `AFTER_COMMIT` so a transaction rollback never leaks a receipt.

### Registration writes (RFC C1 #330)

`PaymentService` and `PaymentFulfillmentService` import **zero** Event
models. Every registration mutation travels as a sealed
`RegistrationFulfillment` intent through `RegistrationFulfillmentGateway`.
This is the invariant that keeps refunds and cancellations decoupled from
event-scope code — see I.9 for the cancel-event integration.

## 5. API surface

### User-facing (auth required)

| Method | Path                                    | Auth                | Notes                                   |
| ------ | --------------------------------------- | ------------------- | --------------------------------------- |
| GET    | `/api/payments/tiers`                   | authenticated       | Cached (`paymentTiers`). Live: PLAYER_CARD only |
| GET    | `/api/payments/my`                      | authenticated       | Current user's own payment history      |
| POST   | `/api/payments/checkout/player-card`    | `ROLE_PLAYER`       | Self-paid card                          |
| POST   | `/api/payments/checkout/player-card-by-coach` | `ROLE_COACH`  | Coach pays for a managed player         |
| POST   | `/api/payments/checkout/team-entry`     | `ROLE_COACH`        | Requires `eventRegistrationId`          |
| POST   | `/api/payments/checkout/upgrade-package` | `ROLE_COACH`       | Pay the delta for a larger package      |
| POST   | `/api/payments/checkout/uniform-request/{id}` | `ROLE_COACH` | Admin-quoted uniform invoice            |
| POST   | `/api/payments/checkout/coach-bulk`     | `ROLE_COACH`        | One session, many line items            |
| POST   | `/api/payments/checkout/player-event`   | `ROLE_PLAYER`       | **Deprecated** — returns 400            |

### Webhook (permitAll)

| Method | Path                    | Notes                                                   |
| ------ | ----------------------- | ------------------------------------------------------- |
| POST   | `/api/payments/webhook` | Stripe-signed. 403 on missing/invalid sig, 400 on other |

### Admin (`ROLE_ADMIN`)

| Method | Path                                     | Notes                                          |
| ------ | ---------------------------------------- | ---------------------------------------------- |
| GET    | `/api/payments/admin/all`                | Every row in `payments`                        |
| GET    | `/api/payments/admin/revenue`            | Aggregate revenue summary (see §6)             |
| POST   | `/api/payments/admin/{paymentId}/refund` | Full or partial refund; body `amountCents?`    |

### Global exception mapping

Via `GlobalExceptionHandler`:

- `StripeException` → 502
- `IllegalArgumentException` → 400
- `IllegalStateException` → 409 (e.g. "Only completed payments can be refunded")
- `UserNotFoundException` → 404

## 6. Permissions matrix

| Role                            | Read own | Read team | Read event | Read all | Refund |
| ------------------------------- | :------: | :-------: | :--------: | :------: | :----: |
| `PLAYER`                        | ✓        | —         | —          | —        | —      |
| `COACH`                         | ✓        | (via team) | (managed) | —        | —      |
| `STAFF` + `UserEventScope=ADMIN`| ✓        | —         | ✓ (scoped) | —        | —      |
| `ADMIN`                         | ✓        | ✓         | ✓          | ✓        | ✓      |

> **Gap:** `/api/payments/my` is the only user-facing payment listing
> endpoint. There is no coach-facing "payments for players I manage" endpoint,
> and no event-scoped read endpoint for `STAFF`. This is the work of I.4
> (coach payment dashboard) and I.7 (admin reconciliation).

## 7. RevenuePanel (admin UI)

File: [RevenuePanel.tsx](../frontend/src/components/admin/revenue/RevenuePanel.tsx).

Reached from `AdminDashboard` → Revenue tab.

### Data sources

- `api.admin.getRevenue()` → `/api/payments/admin/revenue` — summary KPIs
- `api.admin.getAllPayments()` → `/api/payments/admin/all` — raw rows
- `api.admin.getPlayers()` — cross-reference unverified / unpaid players
- `api.admin.getEvents()` — cross-reference event registrations

### Rendering

- Tab switch: `player_cards` | `event_payments`
- Player-card tab: KPI cards (total revenue, cards sold, refund count),
  filtered payment table, list of unverified players (cross-sell prompt).
- Event-payments tab: per-event progress blocks (`paid` / `pending` / `overdue`
  derived via `derivePaymentStatus`), filter by status, filter by type.
- Uses motion presets for list/grid variants; honours prefers-reduced-motion.

### Translation surface

Keys live in `frontend/src/lib/translations/admin.ts` under the `admin.revenue.*`
namespace. Currency-symbol rendering is code-hardcoded (`$`, no i18n yet).

### Accessibility notes

- Status badges use colour **and** icon pairs (CheckCircle2 / Clock / XCircle / AlertTriangle). OK.
- `role="status"` not attached to KPI cards — revisit if screen-reader friendliness is audited.
- Filter `<select>`s have visible labels via `<Filter />` icon + text; OK.

## 8. Flyway migration inventory

| Version | What                                                  |
| ------- | ----------------------------------------------------- |
| V8      | Initial `payments` + `pricing_tiers` tables, 3 seeds  |
| V45     | Flat team pricing — `event_packages.scope`, `event_registrations.{package_id, payment_status}` |
| V47     | `idx_payments_status`; partial UNIQUE on `stripe_session_id` |
| V51     | Removed `FREE` and `TEAM_ENTRY` pricing tiers (seeds) |
| V61     | `payments.new_package_id` column (PACKAGE_UPGRADE)    |
| V67     | `idx_payments_user_id`, `idx_payments_team_id`        |
| V70     | `payments.refunded_at`, `payments.refund_reason`      |

No schema changes anticipated for Group I except possibly a reconciliation
helper column (V94+ — V93 is reserved for the sponsors session).

## 9. Existing test coverage

Payment tests (path: `backend/src/test/java/com/dtached/payment/**`):

| File                                          | Kind                                        |
| --------------------------------------------- | ------------------------------------------- |
| `api/controller/PaymentControllerTest`        | `@WebMvcTest` — endpoint wiring             |
| `application/checkout/CheckoutIntentTest`     | Record-variant unit                         |
| `application/checkout/CheckoutOrchestratorTest` | Mockito — dispatch + settle fan-out      |
| `application/checkout/CheckoutSessionTest`    | Unit — `toClientMap` mapping                |
| `application/checkout/CheckoutExtensibilityTest` | Architecture — new intent variant smoke  |
| `application/checkout/StripeSessionGatewayTest` | Stripe gateway unit                       |
| `application/checkout/TeamEntryCheckoutStrategyTest` | Strategy unit                        |
| `application/checkout/PackageUpgradeCheckoutStrategyTest` | Strategy unit                   |
| `application/checkout/PlayerCardSelfCheckoutStrategyTest` | Strategy unit                   |
| `application/checkout/PlayerCardByCoachCheckoutStrategyTest` | Strategy unit                |
| `application/checkout/BulkCoachCheckoutStrategyTest` | Strategy unit                        |
| `application/checkout/UniformRequestCheckoutStrategyTest` | Strategy unit                   |
| `application/checkout/PaymentDraftWriterTest` | Draft persistence                           |
| `application/checkout/PricingResolverTest`    | Tier resolution                             |
| `application/checkout/PricingTierCodeTest`    | Enum code parse                             |
| `application/checkout/IntentEnvelopeTest`     | Envelope wrapper                            |
| `application/checkout/ResolvedCheckoutTest`   | Resolved checkout record                    |
| `application/service/PaymentFulfillmentServiceTest` | Webhook dispatch                      |
| `application/service/PaymentServiceTest`      | Refund issuance                             |
| `infrastructure/repository/PaymentRepositoryTest` | `@DataJpaTest`                          |
| `domain/entity/PaymentBehaviorTest`           | `markPaid()` / `refund()`                   |

Frontend tests for `RevenuePanel` do **not** currently exist — tracked in
Group I as a follow-up (see I.10).

## 10. Gaps surfaced by this audit (tracked elsewhere)

1. **No `UNIQUE` on `stripe_payment_intent_id`.** Current idempotency is
   session-keyed, which is fine for the single-session-per-intent happy path
   but means direct-PI webhook events can't rely on DB-level uniqueness.
   Acceptable; documented here.
2. **No coach-facing payment read endpoint.** Tracked by I.4 (#825) and I.6 (#846).
3. **No admin reconciliation view** comparing Stripe ↔ Payment ↔ Registration.
   Tracked by I.7 (#856).
4. **No eligibility wiring.** `EligibilityService.canPlay()` does not
   currently consult `Payment.status`. Tracked by I.8 (#865), depends on
   H.10.
5. **Refund flow doesn't handle cancelled events.** Today refunds are manual
   per-payment admin actions. Bulk cancellation of an event's registrations
   is not scripted. Tracked by I.9 (#874).
6. **Translation gap.** `PaymentStatus` enum values (`PENDING` / `COMPLETED`
   / `PARTIALLY_REFUNDED` / `REFUNDED` / `DISPUTED`) are not currently keyed
   in `translations/*.ts`. Player-facing strings render the raw enum. Part
   of I.4 / I.6 scope.
7. **No frontend RevenuePanel test coverage.** Follow-up in I.10.

## 11. Invariants to preserve

When implementing any Group I work, do **not** break these:

- **Webhook idempotency** — `idx_payments_stripe_session` is the production guard rail.
- **RFC C1** — payment code writes registrations only via `RegistrationFulfillmentGateway`.
- **RFC B1** — downstream side-effects (emails, audit, notifications) ride on `AFTER_COMMIT` listeners.
- **Entity transitions** — prefer `Payment.markPaid()` and `Payment.refund(reason)` over direct `setStatus`. The only sanctioned direct `setStatus` sites are `PARTIALLY_REFUNDED` (partial refund) and `DISPUTED` (dispute webhook).
- **No `ROLE_TEAM_MANAGER` in new code** — M-group is ripping those out in parallel. Use `ROLE_COACH` + scope checks.

---

*Last updated: Group I Wave 3 (2026-04). Audit commit: see `Closes #783` in PR.*
