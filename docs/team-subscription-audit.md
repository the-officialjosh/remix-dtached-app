# Team Subscription Audit — Current State

> Scope of I.5 (#836): document whether/how team subscriptions exist,
> identify renewal/cancel/upgrade paths, verify Stripe subscription lifecycle
> handling. **Read-only audit; no code changes.**

## TL;DR

**Dtached does not currently implement recurring team subscriptions.** There
is no `team_subscriptions` table, no `TeamSubscription` entity, no
`stripe_subscription_id`, and no webhook handling for
`invoice.payment_succeeded`, `customer.subscription.updated`, or
`customer.subscription.deleted`. The product ships on a **one-shot
per-event checkout** model: a coach pays a flat `event_packages.price_cents`
charge (payment_type `TEAM_ENTRY`) to register their team for a single
tournament event. There is no monthly/annual billing cycle, no trial, and no
proration.

What this audit establishes is the baseline so that Group I (and future work)
knows what would need to be built — not what needs to be verified.

## 1. Evidence

### 1.1 No subscription schema

`grep -ri "subscription\|recurring" backend/src/main/resources/db/migration/` — **zero matches**.

The closest the schema comes to subscriptions is the `pricing_tiers` table
(V8), which was originally a three-tier flat model. V51 trimmed it to a
single live tier (`PLAYER_CARD`). No `tier_level`, `billing_cycle`, or
`period_end` columns exist anywhere.

### 1.2 No subscription entities

`grep -r "TeamSubscription\|SubscriptionStatus\|BillingCycle" backend/src/main/java` — **zero matches**.

### 1.3 No subscription Stripe events consumed

[PaymentFulfillmentService.handleWebhook](../backend/src/main/java/com/dtached/payment/application/service/PaymentFulfillmentService.java#L66-L103)
switches on three event types — none recurring:

```java
case "checkout.session.completed" -> …
case "charge.refunded"             -> …
case "charge.dispute.created"      -> …
default                            -> log.debug("Unhandled…");
```

Any `invoice.*` or `customer.subscription.*` event sent by Stripe falls into
the `default` branch and is dropped silently at DEBUG log level.

### 1.4 Payment types in use

From [Payment.paymentType](../backend/src/main/java/com/dtached/payment/domain/entity/Payment.java):

| Value                   | Recurring? | Notes                                             |
| ----------------------- | ---------- | ------------------------------------------------- |
| `PLAYER_CARD_SELF`      | No         | One-shot, CAD 9.99                                |
| `PLAYER_CARD_BY_COACH`  | No         | One-shot                                          |
| `TEAM_ENTRY`            | No         | **Per-event** charge against `event_packages`     |
| `PACKAGE_UPGRADE`       | No         | Pay delta to a larger package mid-event           |
| `UNIFORM_REQUEST`       | No         | Admin-quoted invoice                              |
| `PLAYER_EVENT_ENTRY`    | No         | Deprecated (endpoint returns 400)                 |

All settle through `checkout.session.completed` → `orchestrator.settle` →
per-strategy registration write. None create a `Subscription` object on
Stripe's side; the Stripe API surface used is `checkout.Session` in
`payment` mode only (never `subscription` mode).

### 1.5 Team-side state

The closest proxy Dtached has for "team is paid up" is
`event_registrations.payment_status`, projected through
`RegistrationPaymentStatus { UNPAID, PAID, REFUNDED }` (see
[RegistrationPaymentStatus.java](../backend/src/main/java/com/dtached/event/port/RegistrationPaymentStatus.java)).
This is **per-registration per-event**, not per-team-per-period.

## 2. What would "team subscriptions" mean in this product?

The issue body proposes a model equivalent to a SaaS recurring billing. Two
product-level interpretations plausibly land in scope:

1. **Season/league recurring fees.** A team pays monthly or annually to keep
   a roster on the Dtached platform between events. Currently does not exist.
2. **Prepaid credit / bundle.** A team buys a pack of event entries upfront
   and burns them down per registration. Also does not exist.

The Group I roadmap (and this audit) treats both as **future work outside
Group I**. Referenced by the issue but deferred until product direction is
confirmed.

## 3. Renewal / cancel / upgrade paths — current reality

Because there is no subscription entity, the lifecycle paths the issue asks
to verify do not exist. The closest analogues:

### Renewal (recurring charge)

- **Does not happen.** A team that wants to enter the next tournament must
  create a new `event_registration` and complete a new checkout.
- No retry logic, no dunning, no grace period.

### Cancellation

- **Event-registration level only.** Admin force-deletes the package
  (cascade → registrations) via [`PaymentRepository.detachFromRegistrations`](../backend/src/main/java/com/dtached/payment/infrastructure/repository/PaymentRepository.java#L69),
  which nulls `event_registration_id` on affected payments to preserve them
  for accounting while clearing the FK.
- A refund is separately issued through `PaymentService.refundPayment`; the
  bulk "cancel event + refund everyone" path is **not scripted** — this is
  the work of I.9 (#874).

### Upgrade

- **Package upgrade only**, one-shot. A coach pays the delta between the
  current and target package via `PACKAGE_UPGRADE` checkout. See
  [PackageUpgradeCheckoutStrategy](../backend/src/main/java/com/dtached/payment/application/checkout/PackageUpgradeCheckoutStrategy.java).
- **No proration.** The delta is a static `newPackage.price - oldPackage.price`
  (see V61 — `payments.new_package_id` persists the target).
- **No downgrade.** There is no endpoint to reduce a package tier.

## 4. Gaps & open questions

The following would need to exist for I.5 to land in the sense the issue
body implies:

1. **Product decision.** Is a recurring "team on platform" fee desired? If
   not, close I.5 as "no action — one-shot model confirmed" and defer.
2. **Schema work.** `team_subscriptions`, `subscription_events`, Stripe
   customer linkage on `teams`. Would be V94+.
3. **Webhook expansion.** Consume `invoice.payment_succeeded`,
   `customer.subscription.updated`, `customer.subscription.deleted`. New
   handlers need the same idempotency guard rails as the current
   `checkout.session.completed` flow.
4. **Proration semantics.** Upgrade / downgrade mid-period charging needs a
   policy: immediate prorated charge (Stripe default) vs. end-of-period
   charge. No implementation exists either way.
5. **UX surface.** Team manager "my subscription" view (status, next
   invoice, cancel). Currently the only team-facing payment UI is the
   RevenuePanel (admin-only, §7 of [payment-audit.md](./payment-audit.md)).

## 5. Invariants to preserve if subscriptions are ever added

- Same webhook idempotency pattern as one-shot payments: unique index on a
  Stripe surrogate key + early-return on already-applied state.
- RFC C1 (#330) — any team-scope mutation (e.g. marking a subscription
  cancelled) must travel through a `TeamFulfillmentGateway`-style port, not
  a direct repository write from the payment module.
- RFC B1 (#328) — receipt emails, Slack/in-app notifications on renewal
  success/failure must ride on `AFTER_COMMIT` listeners.
- Entity-enforced state machine — model transitions (`activate()`,
  `renew(periodEnd)`, `cancel(reason)`, `pastDue()`) as behavior methods,
  not `setStatus` scatter, per the pattern used for
  [Payment.markPaid / refund](../backend/src/main/java/com/dtached/payment/domain/entity/Payment.java#L99-L141).

## 6. Recommended disposition

I.5 closes as **"audit complete — subscriptions not implemented, deferred
pending product decision."** The downstream Group I items that referenced
"team subscription" in their bodies (I.6 #846, I.10 #886) can proceed on
the one-shot payment model — team payment dashboard lists
`payment_type IN ('TEAM_ENTRY','PACKAGE_UPGRADE')` rows, status tests
exercise the `PENDING → COMPLETED → REFUNDED` state machine.

---

*Paired with [payment-audit.md](./payment-audit.md). Last updated: Group I Wave 3 (2026-04). Audit commit: see `Closes #836` in PR.*
