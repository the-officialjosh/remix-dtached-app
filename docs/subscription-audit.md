# Team Subscription Audit — Current State

> Living reference for Group I (Payments & Subscriptions). Captures the
> production state of the team subscription system as of feat/wave3-i-group.
> Paired with [`docs/payment-audit.md`](./payment-audit.md).
>
> **Scope:** audit only — no schema changes, no behavior changes. Gaps and
> absent features are surfaced here as-found and tracked as separate issues
> in Group I.

## 0. Overview

Dtached does **not** implement recurring team subscriptions. There is no
`team_subscriptions` table, no `TeamSubscription` entity, no
`stripe_subscription_id`, and no webhook handling for any Stripe subscription
lifecycle event (`invoice.payment_succeeded`, `customer.subscription.updated`,
`customer.subscription.deleted`, `invoice.payment_failed`,
`customer.subscription.trial_will_end`). The platform operates on a
**one-shot per-event checkout model**: a coach pays a flat
`event_packages.price_cents` charge (payment_type `TEAM_ENTRY`) to register
their team for a single tournament event. There is no monthly or annual
billing cycle, no trial period, and no proration. Every section below
confirms this absence with direct evidence from the codebase.

---

## 1. Domain model

**Not implemented — gap.**

`grep -r "TeamSubscription\|SubscriptionStatus\|SubscriptionTier\|BillingCycle" backend/src/main/java` returns **zero matches**.

No entity named `TeamSubscription` (or any `*Subscription*`) exists anywhere
under `backend/src/main/java/`. The full list of Java files matching the
glob `**/*Subscription*.java` is empty.

The issue body speculates fields such as `stripe_subscription_id`,
`billing_cycle`, `trial_ends_at`, `current_period_start`, `current_period_end`,
`cancelled_at`, `cancellation_reason`, and `next_invoice_date`. None of these
columns appear in any migration or entity.

The closest proxy for "team is paid up" is
`event_registrations.payment_status`, which mirrors
`RegistrationPaymentStatus { UNPAID, PAID, REFUNDED }` (see
[`RegistrationPaymentStatus.java`](../backend/src/main/java/com/dtached/event/port/RegistrationPaymentStatus.java)).
This is **per-registration per-event**, not a recurring team-level status.

---

## 2. Enums

**Not implemented — gap.**

| Enum              | Exists? | Evidence                                                        |
| ----------------- | ------- | --------------------------------------------------------------- |
| `SubscriptionTier`  | No    | grep across `backend/src/main/java` returns zero matches        |
| `BillingCycle`      | No    | grep across `backend/src/main/java` returns zero matches        |
| `SubscriptionStatus`| No    | grep across `backend/src/main/java` returns zero matches        |

---

## 3. Migrations

**Not implemented — gap.**

`grep -ri "subscription\|recurring" backend/src/main/resources/db/migration/`
returns **zero matches**.

The highest applied migration at the time of this audit is V102
(`V102__event_eligibility_config.sql`). No migration version between V1 and
V102 touches a subscription table, a `stripe_subscription_id` column, or any
billing-cycle field. The migration inventory for payment-adjacent migrations
is documented in full in [`docs/payment-audit.md §8`](./payment-audit.md).

---

## 4. API endpoints

**Not implemented — gap.**

A full controller inventory was confirmed by listing
`backend/src/main/java/com/dtached/**/controller/**Controller.java`. No
controller named `SubscriptionController`, `TeamSubscriptionController`, or
similar exists. The only subscription-adjacent controller is
[`PaymentController.java`](../backend/src/main/java/com/dtached/payment/api/controller/PaymentController.java),
which handles one-shot checkout and the Stripe webhook for
`checkout.session.completed`, `charge.refunded`, and `charge.dispute.created`.

| Endpoint                                        | Status                    |
| ----------------------------------------------- | ------------------------- |
| `POST /api/teams/{teamId}/subscribe`            | Not implemented — gap     |
| `GET  /api/teams/{teamId}/subscription`         | Not implemented — gap     |
| `PATCH /api/teams/{teamId}/subscription`        | Not implemented — gap     |
| `DELETE /api/teams/{teamId}/subscription`       | Not implemented — gap     |
| `POST /api/subscriptions/webhook`               | Not implemented — gap     |

The existing webhook endpoint is `POST /api/payments/webhook` (see §5). It
does not handle any subscription lifecycle events.

---

## 5. Stripe subscription events

**None consumed.**

Handler:
[`PaymentFulfillmentService.handleWebhook`](../backend/src/main/java/com/dtached/payment/application/service/PaymentFulfillmentService.java#L66-L103).

The switch statement routes three event types:

```java
case "checkout.session.completed" -> …
case "charge.refunded"             -> …
case "charge.dispute.created"      -> …
default -> log.debug("Unhandled Stripe event type: {}", event.getType());
```

Any Stripe subscription lifecycle event falls into the `default` branch and
is silently dropped at DEBUG log level. No handler method named
`handleInvoicePaymentSucceeded`, `handleSubscriptionUpdated`,
`handleSubscriptionDeleted`, `handleInvoicePaymentFailed`, or
`handleTrialWillEnd` exists anywhere in the codebase.

| Stripe event                          | Consumed? | Handler               | DB effect              |
| ------------------------------------- | --------- | --------------------- | ---------------------- |
| `invoice.payment_succeeded`           | No        | Not implemented — gap | None                   |
| `customer.subscription.updated`       | No        | Not implemented — gap | None                   |
| `customer.subscription.deleted`       | No        | Not implemented — gap | None                   |
| `invoice.payment_failed`              | No        | Not implemented — gap | None                   |
| `customer.subscription.trial_will_end`| No        | Not implemented — gap | None                   |

---

## 6. Renewal logic

**Not implemented — gap.**

There is no recurring billing. A team that wants to enter the next tournament
must create a new `event_registration` row and complete a new Stripe Checkout
session (`checkout.session.completed`). There is no Stripe `Subscription`
object created at any point; the Checkout API is always called in `payment`
mode.

- No retry / dunning logic.
- No `PAST_DUE` status exists anywhere in the domain.
- No grace-period, no lockout on payment failure.

---

## 7. Cancellation logic

**Not implemented at subscription level — gap.**

There is no `TeamSubscription` entity to cancel. Event-registration-level
cancellation does exist:

- Admin force-deletes an event package, which cascades to registrations.
  [`PaymentRepository.detachFromRegistrations`](../backend/src/main/java/com/dtached/payment/infrastructure/repository/PaymentRepository.java)
  NULLs `event_registration_id` on affected `payments` rows to preserve
  accounting.
- A manual refund is then issued via `PaymentService.refundPayment`.
- The bulk "cancel event + refund everyone" path is **not scripted** — this
  is the work of I.9 (#874).

There is no soft-delete field (`deleted_at`) on a subscription entity because
the entity does not exist. The `deleted_at` pattern is used on `payments`
(via `SoftDeletableEntity`, added in V64).

---

## 8. Upgrade / downgrade

**Partial — package upgrade only, no proration, no downgrade.**

A coach can upgrade to a larger event package mid-registration via
`PACKAGE_UPGRADE` checkout
([`PackageUpgradeCheckoutStrategy.java`](../backend/src/main/java/com/dtached/payment/application/checkout/PackageUpgradeCheckoutStrategy.java)).
The delta is a static `newPackage.price_cents - oldPackage.price_cents`
comparison. The target package ID is persisted to `payments.new_package_id`
(added in V61).

| Scenario              | Status                         | Notes                                             |
| --------------------- | ------------------------------ | ------------------------------------------------- |
| Event package upgrade | Implemented (one-shot)         | Static price delta, no Stripe proration API call  |
| Event package downgrade | Not implemented — gap        | No endpoint or logic                              |
| Subscription tier upgrade | Not implemented — gap      | No subscription entity                           |
| Subscription tier downgrade | Not implemented — gap    | No subscription entity                           |
| Mid-period proration   | Not implemented — gap         | No Stripe `subscription_proration_behavior` usage |

---

## 9. Idempotency

**Not applicable for subscriptions — gap.**

There is no subscription entity and no subscription webhook handler, so there
is no subscription-level idempotency concern today. The existing one-shot
payment idempotency (partial UNIQUE index on `stripe_session_id WHERE NOT
NULL`, pessimistic write lock in `PaymentRepository.findAllByStripeSessionId`)
is documented in [`docs/payment-audit.md §4`](./payment-audit.md).

If subscription webhooks are ever added, each handler would need an
equivalent guard: a unique index on a Stripe subscription ID column plus an
early-return on already-applied terminal state (mirroring the
`charge.refunded` idempotency pattern in
[`PaymentFulfillmentService`](../backend/src/main/java/com/dtached/payment/application/service/PaymentFulfillmentService.java#L165-L193)).

---

## 10. Frontend UI

**Not implemented — gap.**

`find frontend/src -name "*Subscription*"` returns zero matches.
`grep -ri "subscription" frontend/src/` returns only two hits, both referring
to SSE (Server-Sent Events) subscriptions in
`src/components/pages/GameDetailPage.tsx` and
`src/components/pages/StaffScorePage.tsx` — unrelated to billing.

No `TeamSubscription*.tsx` component, no subscription management page, and
no "my subscription" view exists in the frontend. The only team-facing
payment UI is the admin-only
[`RevenuePanel.tsx`](../frontend/src/components/admin/revenue/RevenuePanel.tsx),
documented in [`docs/payment-audit.md §7`](./payment-audit.md).

---

## 11. Test coverage

**Not implemented — gap.**

| File pattern searched                             | Exists? |
| ------------------------------------------------- | ------- |
| `SubscriptionRepositoryTest`                      | No      |
| `TeamSubscriptionServiceTest`                     | No      |
| `StripeSubscriptionWebhookTest`                   | No      |
| `*Subscription*.test.tsx`                         | No      |

`grep -r "Subscription" backend/src/test` returns zero matches. There is
nothing to cover because the subscription domain does not exist. Once
subscription entities and handlers are built, every custom `@Query` in a
`SubscriptionRepository` will require a `@DataJpaTest` slice test, and every
webhook handler branch will require a `PaymentFulfillmentService`-style
Mockito test (following the pattern in
[`PaymentFulfillmentServiceTest`](../backend/src/test/java/com/dtached/payment/application/service/PaymentFulfillmentServiceTest.java)).

---

## 12. Permissions

**Not implemented — gap.**

No `@PreAuthorize` rule for subscription endpoints exists because no
subscription controller exists. When built, the expected permission matrix
would be:

| Role / context   | Read own subscription | Manage subscription | Admin override |
| ---------------- | :-------------------: | :-----------------: | :------------: |
| `ROLE_COACH`     | (own team)            | (own team)          | —              |
| `ROLE_ADMIN`     | all teams             | all teams           | full           |
| Stripe webhook   | n/a (permitAll + sig) | n/a                 | n/a            |

The existing webhook endpoint (`POST /api/payments/webhook`) uses `permitAll`
with Stripe signature verification as the only guard
([`PaymentFulfillmentService.handleWebhook`](../backend/src/main/java/com/dtached/payment/application/service/PaymentFulfillmentService.java#L66-L78)).
The same pattern must be applied to any future subscription webhook handler.

---

## 13. Known gaps

The following are confirmed absent as of this audit:

1. **No `team_subscriptions` table.** No migration version (V1–V102) creates
   it. Would need V103+ (V93 is consumed by three parallel feature migrations
   in the current branch; V94 by sponsor placement indexes).

2. **No subscription Stripe webhook handlers.** `invoice.payment_succeeded`,
   `customer.subscription.updated`, `customer.subscription.deleted`,
   `invoice.payment_failed`, and `customer.subscription.trial_will_end` are
   all silently dropped. Any dropped event is not logged at WARN or ERROR,
   only at DEBUG — there would be no operational alert if Stripe fires them.

3. **No trial-end notification.** `customer.subscription.trial_will_end` is
   unhandled (see §5). No email or in-app notification would be sent.

4. **No dunning / PAST_DUE state.** `invoice.payment_failed` is unhandled.
   There is no `PAST_DUE` status in the payment or registration domain.

5. **No subscription audit log.** The `audit_log` table (see V27, V72) is
   populated by `AuditService` for disputes and other events, but has no
   subscription event rows because the subscription system does not exist.

6. **No tier downgrade path.** Even the one-shot `PACKAGE_UPGRADE` has no
   corresponding downgrade endpoint.

7. **No proration.** The package upgrade calculates a static price delta.
   Stripe's `subscription_proration_behavior` API is never called.

8. **No coach-facing subscription UI.** Tracked broadly under I.6 (#846) for
   the coach payment dashboard; subscription-specific views are entirely
   absent.

9. **No product decision on recurring model.** The business has not confirmed
   whether "team subscription" means a season fee, a prepaid entry bundle, or
   something else. This decision gates all implementation work.

---

## 14. Recommended disposition

I.5 closes as **"audit complete — team subscriptions not implemented, deferred
pending product decision."** Downstream Group I items that reference "team
subscription" (I.6 #846, I.10 #886) can proceed on the existing one-shot
payment model — a team payment dashboard lists
`payment_type IN ('TEAM_ENTRY', 'PACKAGE_UPGRADE')` rows; status tests
exercise the existing `PENDING → COMPLETED → REFUNDED` state machine.

When the product decision on recurring billing lands, the build order would be:

1. Schema migration: `team_subscriptions` table with `stripe_subscription_id`,
   `tier`, `billing_cycle`, `status`, `trial_ends_at`, `current_period_start`,
   `current_period_end`, `cancelled_at`, `cancellation_reason`.
2. Entity + enums: `TeamSubscription`, `SubscriptionTier`, `BillingCycle`,
   `SubscriptionStatus` with entity-enforced state machine methods.
3. Webhook expansion: handlers for all five Stripe subscription events listed
   in §5, each guarded by a unique index on `stripe_subscription_id`.
4. API endpoints: POST subscribe, GET, PATCH (upgrade), DELETE (cancel).
5. Frontend: coach "my subscription" page and admin subscription management.
6. Tests: `@DataJpaTest` for repository, Mockito for service, Vitest for UI.

---

*Paired with [`docs/payment-audit.md`](./payment-audit.md). Last updated:
Group I Wave 3 (2026-04). Audit commit: see `Closes #836` in PR.*
