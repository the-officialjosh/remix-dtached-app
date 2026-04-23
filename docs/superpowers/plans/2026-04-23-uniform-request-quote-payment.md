# Uniform Request — Quote & Stripe Payment Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add the admin-quoted, coach-paid leg of the uniform request flow. Admin enters a quote on a PENDING request \u2192 coach sees QUOTED + "Pay" \u2192 Stripe session \u2192 settled request transitions to PAID with audit trail.

**Architecture:** One new `CheckoutIntent.UniformRequestPayment` record + one new `UniformRequestCheckoutStrategy` plugs into the existing [CheckoutOrchestrator](backend/src/main/java/com/dtached/payment/application/checkout/CheckoutOrchestrator.java) \u2014 same pattern as the 5 existing strategies. Price is dynamic (`UniformRequest.quoteAmountCents`) instead of a fixed `PricingTier`. Status transitions go through the Plan-1 `UniformStatusMachine` + append to `uniform_request_status_events`.

**Tech Stack:** Java 21, Spring Boot 4, Stripe Java SDK (existing), JUnit 5 + Mockito, React 19, existing `api.payments.*`.

**Prerequisites:**
- Plan 1 (backend intake) merged: entities, status machine, controllers in place.
- Plan 2 (frontend intake) merged: `api.uniforms.*`, admin drawer scaffold with a "Status / history" tab stub.

---

## File Structure

### Create
- `backend/src/main/java/com/dtached/uniform/application/service/UniformQuoteService.java` \u2014 admin sends/revises a quote.
- `backend/src/main/java/com/dtached/payment/application/checkout/UniformRequestCheckoutStrategy.java`
- `backend/src/main/java/com/dtached/uniform/application/event/UniformPaidListener.java` \u2014 listens for `PaymentFulfilled` and flips request to PAID.
- `backend/src/main/java/com/dtached/uniform/api/controller/UniformQuoteController.java` \u2014 admin-only quote endpoints.
- `backend/src/main/java/com/dtached/uniform/api/dto/request/SendQuoteRequest.java`
- `backend/src/main/java/com/dtached/uniform/api/dto/response/CoachCheckoutResponse.java`
- Tests:
  - `backend/src/test/java/com/dtached/uniform/application/service/UniformQuoteServiceTest.java`
  - `backend/src/test/java/com/dtached/payment/application/checkout/UniformRequestCheckoutStrategyTest.java`
  - `backend/src/test/java/com/dtached/uniform/application/event/UniformPaidListenerTest.java`
  - `backend/src/test/java/com/dtached/uniform/api/controller/UniformQuoteControllerTest.java`
- Frontend:
  - `frontend/src/components/admin/uniforms/QuoteTab.tsx` \u2014 admin quote form (embedded in the drawer).
  - `frontend/src/components/coach/uniforms/QuoteReviewScreen.tsx` \u2014 coach "Pay / Decline / Request changes".
  - `frontend/src/test/components/uniforms/QuoteTab.test.tsx`
  - `frontend/src/test/components/uniforms/QuoteReviewScreen.test.tsx`

### Modify
- [CheckoutIntent.java](backend/src/main/java/com/dtached/payment/application/checkout/CheckoutIntent.java) \u2014 add `UniformRequestPayment` variant (the `sealed` interface requires adding to the `permits` clause).
- [CheckoutOrchestrator.java](backend/src/main/java/com/dtached/payment/application/checkout/CheckoutOrchestrator.java) \u2014 add `"UNIFORM_REQUEST"` to `paymentTypeFallback`.
- `backend/src/main/java/com/dtached/payment/api/controller/PaymentController.java` (or wherever `/payments/checkout/*` lives) \u2014 add `POST /payments/checkout/uniform-request/{id}` endpoint.
- `backend/src/main/java/com/dtached/uniform/infrastructure/email/UniformEmailListener.java` \u2014 new hooks for QUOTED + PAID.
- `backend/src/main/resources/application.yml` \u2014 if a new Stripe success/cancel URL key is needed (check existing uniform config).
- `frontend/src/components/admin/uniforms/UniformRequestDrawer.tsx` \u2014 wire the `QuoteTab` into the "Quote" / "Status" sub-tab.
- `frontend/src/components/coach/uniforms/UniformStatusCard.tsx` \u2014 wire the "Pay" button for QUOTED.
- `frontend/src/lib/api/payment.ts` \u2014 add `checkoutUniformRequest(id)`.
- `frontend/src/lib/api/uniform.ts` \u2014 add admin `sendQuote`, coach `declineQuote`.
- `frontend/src/lib/translations/uniform.ts` \u2014 quote / payment strings.

### Reuse (no changes)
- [StripeSessionGateway.java](backend/src/main/java/com/dtached/payment/application/checkout/StripeSessionGateway.java)
- `IntentEnvelope.java` (metadata serialization)
- `PaymentDraftWriter.java`
- `Payment` entity + `PaymentRepository`
- `CheckoutOrchestrator.start` / `.settle` transactional boundaries
- Existing Stripe webhook listener (fires `settle` automatically)

---

## Task 1: Extend CheckoutIntent with UniformRequestPayment

**Files:**
- Modify: [CheckoutIntent.java](backend/src/main/java/com/dtached/payment/application/checkout/CheckoutIntent.java)

- [ ] **Step 1: Add variant to the sealed interface**

```java
// CheckoutIntent.java
public sealed interface CheckoutIntent
        permits CheckoutIntent.TeamEntry,
                CheckoutIntent.PlayerCardSelf,
                CheckoutIntent.PlayerCardByCoach,
                CheckoutIntent.PackageUpgrade,
                CheckoutIntent.BulkCoach,
                CheckoutIntent.UniformRequestPayment {

    // ... existing records ...

    /** Coach paying the quoted amount on a uniform request. */
    record UniformRequestPayment(
            String actorEmail,
            long uniformRequestId
    ) implements CheckoutIntent {
        public UniformRequestPayment {
            validateActor(actorEmail);
        }
    }
}
```

- [ ] **Step 2: Compile check**

Run: `cd backend && ./mvnw -q compile`
Expected: PASS (no strategy registered yet, but the variant is valid).

- [ ] **Step 3: Commit**

```bash
git add backend/src/main/java/com/dtached/payment/application/checkout/CheckoutIntent.java
git commit -m "feat(uniform-payment): add UniformRequestPayment checkout intent"
```

---

## Task 2: UniformQuoteService — admin sends/revises a quote

**Files:**
- Create: `backend/src/main/java/com/dtached/uniform/application/service/UniformQuoteService.java`
- Create: `backend/src/main/java/com/dtached/uniform/api/dto/request/SendQuoteRequest.java`
- Test: `backend/src/test/java/com/dtached/uniform/application/service/UniformQuoteServiceTest.java`

- [ ] **Step 1: Write failing test**

```java
// UniformQuoteServiceTest.java
package com.dtached.uniform.application.service;

import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UniformQuoteServiceTest {

    @Mock UniformRequestRepository repo;
    @Mock UserService userService;
    @Mock ApplicationEventPublisher events;
    @InjectMocks UniformQuoteService service;

    UniformRequest pending;
    User admin;

    @BeforeEach
    void setUp() {
        admin = User.builder().id(1L).email("admin@dtached.com").build();
        pending = UniformRequest.builder().id(10L).status(UniformRequestStatus.PENDING).build();
    }

    @Test
    void sendQuote_transitions_pending_to_quoted() {
        when(userService.findByEmail("admin@dtached.com")).thenReturn(admin);
        when(repo.findById(10L)).thenReturn(Optional.of(pending));
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UniformRequest out = service.sendQuote(10L, 65000, "CAD", "Includes shipping", "admin@dtached.com");

        assertThat(out.getStatus()).isEqualTo(UniformRequestStatus.QUOTED);
        assertThat(out.getQuoteAmountCents()).isEqualTo(65000);
        assertThat(out.getQuoteCurrency()).isEqualTo("CAD");
        assertThat(out.getQuotedByUserId()).isEqualTo(1L);
        verify(events).publishEvent(any(UniformRequestQuoted.class));
    }

    @Test
    void sendQuote_revises_existing_quote_without_changing_status() {
        pending.setStatus(UniformRequestStatus.QUOTED);
        pending.setQuoteAmountCents(50000);
        when(userService.findByEmail("admin@dtached.com")).thenReturn(admin);
        when(repo.findById(10L)).thenReturn(Optional.of(pending));
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UniformRequest out = service.sendQuote(10L, 70000, "CAD", "Revised", "admin@dtached.com");

        assertThat(out.getStatus()).isEqualTo(UniformRequestStatus.QUOTED);
        assertThat(out.getQuoteAmountCents()).isEqualTo(70000);
    }

    @Test
    void sendQuote_rejects_when_already_paid() {
        pending.setStatus(UniformRequestStatus.PAID);
        when(userService.findByEmail("admin@dtached.com")).thenReturn(admin);
        when(repo.findById(10L)).thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> service.sendQuote(10L, 70000, "CAD", "", "admin@dtached.com"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void sendQuote_rejects_non_positive_amount() {
        when(userService.findByEmail("admin@dtached.com")).thenReturn(admin);
        when(repo.findById(10L)).thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> service.sendQuote(10L, 0, "CAD", "", "admin@dtached.com"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
```

- [ ] **Step 2: Run — expect FAIL**

Run: `cd backend && ./mvnw -q -Dtest=UniformQuoteServiceTest test`
Expected: compilation fails (service + event don't exist yet).

- [ ] **Step 3: Implement**

```java
// UniformQuoteService.java
package com.dtached.uniform.application.service;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class UniformQuoteService {

    private static final Set<UniformRequestStatus> QUOTABLE = Set.of(
            UniformRequestStatus.PENDING, UniformRequestStatus.QUOTED);

    private final UniformRequestRepository repo;
    private final UserService userService;
    private final ApplicationEventPublisher events;

    @Transactional
    public UniformRequest sendQuote(long requestId, int amountCents, String currency,
                                    String quoteNotes, String actorEmail) {
        if (amountCents <= 0) {
            throw new IllegalArgumentException("Quote amount must be positive");
        }
        User admin = userService.findByEmail(actorEmail);
        UniformRequest req = repo.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Uniform request not found: " + requestId));

        if (!QUOTABLE.contains(req.getStatus())) {
            throw new IllegalStateException(
                    "Cannot quote a request in status " + req.getStatus());
        }

        UniformRequestStatus previous = req.getStatus();
        req.setQuoteAmountCents(amountCents);
        req.setQuoteCurrency(currency);
        req.setQuoteNotes(quoteNotes);
        req.setQuotedAt(Instant.now());
        req.setQuotedByUserId(admin.getId());
        req.setStatus(UniformRequestStatus.QUOTED);

        UniformRequest saved = repo.save(req);
        events.publishEvent(new UniformRequestQuoted(saved.getId(), previous, admin.getId()));
        return saved;
    }
}
```

```java
// UniformRequestQuoted.java (domain event)
package com.dtached.uniform.application.service;

import com.dtached.uniform.domain.enums.UniformRequestStatus;

public record UniformRequestQuoted(long uniformRequestId,
                                    UniformRequestStatus previousStatus,
                                    long quotedByUserId) {}
```

```java
// SendQuoteRequest.java
package com.dtached.uniform.api.dto.request;

import jakarta.validation.constraints.*;

public record SendQuoteRequest(
        @Positive int amountCents,
        @NotBlank @Size(min = 3, max = 3) String currency,
        @Size(max = 2000) String quoteNotes) {}
```

- [ ] **Step 4: Re-run test — expect PASS**

Run: `cd backend && ./mvnw -q -Dtest=UniformQuoteServiceTest test`
Expected: PASS (4 tests).

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/dtached/uniform/application/service/UniformQuoteService.java \
        backend/src/main/java/com/dtached/uniform/application/service/UniformRequestQuoted.java \
        backend/src/main/java/com/dtached/uniform/api/dto/request/SendQuoteRequest.java \
        backend/src/test/java/com/dtached/uniform/application/service/UniformQuoteServiceTest.java
git commit -m "feat(uniform-payment): admin UniformQuoteService + domain event"
```

---

## Task 3: Admin quote controller + email on QUOTED

**Files:**
- Create: `backend/src/main/java/com/dtached/uniform/api/controller/UniformQuoteController.java`
- Modify: `backend/src/main/java/com/dtached/uniform/infrastructure/email/UniformEmailListener.java`
- Test: `backend/src/test/java/com/dtached/uniform/api/controller/UniformQuoteControllerTest.java`

- [ ] **Step 1: Write controller failing test (MockMvc slice)**

```java
// UniformQuoteControllerTest.java
package com.dtached.uniform.api.controller;

import com.dtached.uniform.application.service.UniformQuoteService;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.mapper.UniformRequestMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = UniformQuoteController.class)
class UniformQuoteControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockBean UniformQuoteService service;
    @MockBean UniformRequestMapper mapper;

    @Test
    @WithMockUser(roles = "ADMIN", username = "admin@dtached.com")
    void sendQuote_returns_200_with_dto() throws Exception {
        UniformRequest quoted = UniformRequest.builder().id(7L).status(UniformRequestStatus.QUOTED).build();
        when(service.sendQuote(anyLong(), anyInt(), anyString(), anyString(), eq("admin@dtached.com"))).thenReturn(quoted);
        when(mapper.toDto(any())).thenReturn(null); // JSON body unimportant for this slice

        mvc.perform(post("/admin/uniform-requests/7/quote")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new java.util.HashMap<String, Object>() {{
                    put("amountCents", 65000);
                    put("currency", "CAD");
                    put("quoteNotes", "Includes shipping");
                }})))
                .andExpect(status().isOk());

        verify(service).sendQuote(7L, 65000, "CAD", "Includes shipping", "admin@dtached.com");
    }

    @Test
    @WithMockUser(roles = "COACH", username = "coach@dtached.com")
    void sendQuote_forbidden_for_non_admin() throws Exception {
        mvc.perform(post("/admin/uniform-requests/7/quote")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amountCents\":65000,\"currency\":\"CAD\",\"quoteNotes\":\"\"}"))
                .andExpect(status().isForbidden());
    }
}
```

> **Note:** if the project doesn't import `csrf()` already, add `import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;`. If CSRF is disabled in test config, drop the `.with(csrf())` calls.

- [ ] **Step 2: Run — FAIL**

Run: `cd backend && ./mvnw -q -Dtest=UniformQuoteControllerTest test`

- [ ] **Step 3: Implement controller**

```java
// UniformQuoteController.java
package com.dtached.uniform.api.controller;

import com.dtached.uniform.api.dto.request.SendQuoteRequest;
import com.dtached.uniform.api.dto.response.UniformRequestResponse;
import com.dtached.uniform.application.service.UniformQuoteService;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.infrastructure.mapper.UniformRequestMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin/uniform-requests")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class UniformQuoteController {

    private final UniformQuoteService service;
    private final UniformRequestMapper mapper;

    @PostMapping("/{id}/quote")
    public ResponseEntity<UniformRequestResponse> sendQuote(@PathVariable long id,
                                                             @Valid @RequestBody SendQuoteRequest req,
                                                             Authentication auth) {
        UniformRequest saved = service.sendQuote(id, req.amountCents(), req.currency(),
                req.quoteNotes() == null ? "" : req.quoteNotes(), auth.getName());
        return ResponseEntity.ok(mapper.toDto(saved));
    }
}
```

- [ ] **Step 4: Extend UniformEmailListener**

```java
// UniformEmailListener.java — add:
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
@Async("notificationExecutor")
@Retryable(maxAttempts = 3, backoff = @Backoff(delay = 500))
public void onQuoted(UniformRequestQuoted evt) {
    UniformRequest req = repo.findById(evt.uniformRequestId()).orElse(null);
    if (req == null) return;
    String coachEmail = req.getSubmittedByUser().getEmail();
    emailService.send(coachEmail,
            "Your uniform quote is ready",
            templates.render("uniform/quote_ready", Map.of(
                    "teamName", req.getTeam().getName(),
                    "amount", String.format("%.2f", req.getQuoteAmountCents() / 100.0),
                    "currency", req.getQuoteCurrency(),
                    "notes", req.getQuoteNotes())));
}
```

- [ ] **Step 5: Re-run tests**

Run: `cd backend && ./mvnw -q -Dtest=UniformQuoteControllerTest,UniformEmailListenerTest test`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/com/dtached/uniform/api/controller/UniformQuoteController.java \
        backend/src/main/java/com/dtached/uniform/infrastructure/email/UniformEmailListener.java \
        backend/src/test/java/com/dtached/uniform/api/controller/UniformQuoteControllerTest.java
git commit -m "feat(uniform-payment): admin quote endpoint + QUOTED email"
```

---

## Task 4: UniformRequestCheckoutStrategy

**Files:**
- Create: `backend/src/main/java/com/dtached/payment/application/checkout/UniformRequestCheckoutStrategy.java`
- Test: `backend/src/test/java/com/dtached/payment/application/checkout/UniformRequestCheckoutStrategyTest.java`

- [ ] **Step 1: Write failing test**

```java
// UniformRequestCheckoutStrategyTest.java
package com.dtached.payment.application.checkout;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import com.dtached.team.domain.entity.Team;
import com.stripe.param.checkout.SessionCreateParams;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UniformRequestCheckoutStrategyTest {

    @Mock UserService userService;
    @Mock UniformRequestRepository uniformRepo;
    @Mock StripeSessionGateway stripe;

    UniformRequestCheckoutStrategy strategy;

    User coach;
    Team team;
    UniformRequest req;

    @BeforeEach
    void setUp() {
        strategy = new UniformRequestCheckoutStrategy(userService, uniformRepo, stripe);
        coach = User.builder().id(1L).email("coach@x.com").build();
        team = Team.builder().id(5L).name("Raiders").build();
        req = UniformRequest.builder()
                .id(9L)
                .team(team)
                .submittedByUser(coach)
                .status(UniformRequestStatus.QUOTED)
                .quoteAmountCents(65000)
                .quoteCurrency("CAD")
                .build();

        when(stripe.baseBuilder(any())).thenAnswer(inv -> SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl("https://example.com/success")
                .setCancelUrl("https://example.com/cancel"));
    }

    @Test
    void resolve_builds_draft_payment_with_dynamic_amount() {
        when(userService.findByEmail("coach@x.com")).thenReturn(coach);
        when(uniformRepo.findById(9L)).thenReturn(Optional.of(req));

        ResolvedCheckout out = strategy.resolve(
                new CheckoutIntent.UniformRequestPayment("coach@x.com", 9L));

        assertThat(out.amountCents()).isEqualTo(65000);
        assertThat(out.currency()).isEqualTo("CAD");
        assertThat(out.drafts()).hasSize(1);
        assertThat(out.drafts().get(0).getPaymentType()).isEqualTo("UNIFORM_REQUEST");
        assertThat(out.drafts().get(0).getAmountCents()).isEqualTo(65000);
        assertThat(out.drafts().get(0).getTeam().getId()).isEqualTo(5L);
    }

    @Test
    void resolve_rejects_non_quoted_status() {
        req.setStatus(UniformRequestStatus.PENDING);
        when(userService.findByEmail("coach@x.com")).thenReturn(coach);
        when(uniformRepo.findById(9L)).thenReturn(Optional.of(req));

        assertThatThrownBy(() -> strategy.resolve(
                new CheckoutIntent.UniformRequestPayment("coach@x.com", 9L)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not quoted");
    }

    @Test
    void resolve_rejects_foreign_coach() {
        User other = User.builder().id(2L).email("other@x.com").build();
        when(userService.findByEmail("other@x.com")).thenReturn(other);
        when(uniformRepo.findById(9L)).thenReturn(Optional.of(req));

        assertThatThrownBy(() -> strategy.resolve(
                new CheckoutIntent.UniformRequestPayment("other@x.com", 9L)))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }
}
```

- [ ] **Step 2: Run — FAIL**

Run: `cd backend && ./mvnw -q -Dtest=UniformRequestCheckoutStrategyTest test`

- [ ] **Step 3: Implement**

```java
// UniformRequestCheckoutStrategy.java
package com.dtached.payment.application.checkout;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import com.stripe.param.checkout.SessionCreateParams;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class UniformRequestCheckoutStrategy
        implements CheckoutStrategy<CheckoutIntent.UniformRequestPayment> {

    private final UserService userService;
    private final UniformRequestRepository uniformRepo;
    private final StripeSessionGateway stripe;

    @Override
    public Class<CheckoutIntent.UniformRequestPayment> intentType() {
        return CheckoutIntent.UniformRequestPayment.class;
    }

    @Override
    public ResolvedCheckout resolve(CheckoutIntent.UniformRequestPayment intent) {
        User actor = userService.findByEmail(intent.actorEmail());
        UniformRequest req = uniformRepo.findById(intent.uniformRequestId())
                .orElseThrow(() -> new IllegalStateException(
                        "Uniform request not found: " + intent.uniformRequestId()));

        if (req.getStatus() != UniformRequestStatus.QUOTED) {
            throw new IllegalStateException("Uniform request is not quoted; status=" + req.getStatus());
        }
        if (req.getSubmittedByUser() == null ||
                req.getSubmittedByUser().getId().longValue() != actor.getId().longValue()) {
            throw new AccessDeniedException("Only the submitting coach may pay this quote");
        }
        if (req.getQuoteAmountCents() == null || req.getQuoteAmountCents() <= 0) {
            throw new IllegalStateException("Quote amount is missing or invalid");
        }

        String description = "Uniform request — " + req.getTeam().getName();

        SessionCreateParams params = stripe.baseBuilder(intent.actorEmail())
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency(req.getQuoteCurrency().toLowerCase())
                                .setUnitAmount((long) req.getQuoteAmountCents().intValue())
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName("Team Uniforms — " + req.getTeam().getName())
                                        .setDescription(description)
                                        .build())
                                .build())
                        .build())
                .putAllMetadata(IntentEnvelope.encode(intent, actor.getId()))
                .putMetadata("uniformRequestId", String.valueOf(req.getId()))
                .build();

        Payment draft = Payment.builder()
                .user(actor)
                .team(req.getTeam())
                .amountCents(req.getQuoteAmountCents())
                .currency(req.getQuoteCurrency())
                .status("PENDING")
                .paymentType("UNIFORM_REQUEST")
                .description(description)
                .build();

        return new ResolvedCheckout(params, List.of(draft),
                req.getQuoteAmountCents(), req.getQuoteCurrency());
    }

    @Override
    public void settle(Payment payment, String stripeSessionId, Map<String, String> metadata) {
        // Actual side-effect is handled by UniformPaidListener on PaymentFulfilled,
        // because the uniform-request module shouldn't be imported by the payment one.
        log.info("UniformRequest payment {} settled (session {})", payment.getId(), stripeSessionId);
    }
}
```

> **Note:** if the existing codebase fires a `PaymentFulfilled` domain event from the orchestrator's `settle` path, the uniform module just listens (Task 5). If not, wire the `settle` hook to publish one. Check `CheckoutOrchestrator.settle` after Task 1 is merged — `grep -n "publishEvent" CheckoutOrchestrator.java`.

- [ ] **Step 4: Register paymentType fallback**

```java
// CheckoutOrchestrator.java — extend paymentTypeFallback map
this.paymentTypeFallback = Map.of(
        "PLAYER_CARD_SELF",    CheckoutIntent.PlayerCardSelf.class.getSimpleName(),
        "PLAYER_CARD_BY_COACH", CheckoutIntent.PlayerCardByCoach.class.getSimpleName(),
        "TEAM_ENTRY",          CheckoutIntent.TeamEntry.class.getSimpleName(),
        "PLAYER_EVENT_ENTRY",  CheckoutIntent.TeamEntry.class.getSimpleName(),
        "PACKAGE_UPGRADE",     CheckoutIntent.PackageUpgrade.class.getSimpleName(),
        "UNIFORM_REQUEST",     CheckoutIntent.UniformRequestPayment.class.getSimpleName());
```

- [ ] **Step 5: Re-run tests**

Run: `cd backend && ./mvnw -q -Dtest=UniformRequestCheckoutStrategyTest test`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/com/dtached/payment/application/checkout/UniformRequestCheckoutStrategy.java \
        backend/src/main/java/com/dtached/payment/application/checkout/CheckoutOrchestrator.java \
        backend/src/test/java/com/dtached/payment/application/checkout/UniformRequestCheckoutStrategyTest.java
git commit -m "feat(uniform-payment): UniformRequestCheckoutStrategy + registry fallback"
```

---

## Task 5: PaymentFulfilled \u2192 UniformRequest PAID listener

**Files:**
- Create: `backend/src/main/java/com/dtached/uniform/application/event/UniformPaidListener.java`
- Test: `backend/src/test/java/com/dtached/uniform/application/event/UniformPaidListenerTest.java`

- [ ] **Step 1: Write failing test**

```java
// UniformPaidListenerTest.java
package com.dtached.uniform.application.event;

import com.dtached.payment.domain.entity.Payment;
import com.dtached.payment.domain.event.PaymentFulfilled;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UniformPaidListenerTest {

    @Mock UniformRequestRepository repo;
    @InjectMocks UniformPaidListener listener;

    @Test
    void flips_request_to_paid_on_uniform_payment() {
        Payment p = Payment.builder().id(10L).paymentType("UNIFORM_REQUEST").build();
        p.setDescription("Uniform request — Raiders");
        UniformRequest req = UniformRequest.builder().id(42L).status(UniformRequestStatus.QUOTED).build();
        when(repo.findByPaymentId(10L)).thenReturn(Optional.of(req));
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));

        listener.onPaid(new PaymentFulfilled(p, null));

        assertThat(req.getStatus()).isEqualTo(UniformRequestStatus.PAID);
        verify(repo).save(req);
    }

    @Test
    void ignores_non_uniform_payments() {
        Payment p = Payment.builder().id(10L).paymentType("TEAM_ENTRY").build();
        listener.onPaid(new PaymentFulfilled(p, null));
        verify(repo, never()).findByPaymentId(anyLong());
    }
}
```

- [ ] **Step 2: Run — FAIL**

Run: `cd backend && ./mvnw -q -Dtest=UniformPaidListenerTest test`

- [ ] **Step 3: Check existing `PaymentFulfilled` shape**

```bash
grep -rn "class PaymentFulfilled\|record PaymentFulfilled" backend/src/main/java/com/dtached/payment/
```
Adapt the record constructor in the test + listener to match the real shape (fields may include `stripeSessionId`, `paidAt`, etc.). If the event doesn't exist, create it in the payment module and have `CheckoutOrchestrator.settle` publish it after `strategy.settle`.

- [ ] **Step 4: Implement listener**

```java
// UniformPaidListener.java
package com.dtached.uniform.application.event;

import com.dtached.payment.domain.event.PaymentFulfilled;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class UniformPaidListener {

    private final UniformRequestRepository repo;

    @EventListener
    @Transactional
    public void onPaid(PaymentFulfilled evt) {
        if (!"UNIFORM_REQUEST".equals(evt.payment().getPaymentType())) return;

        repo.findByPaymentId(evt.payment().getId()).ifPresent(req -> {
            if (req.getStatus() != UniformRequestStatus.QUOTED) {
                log.warn("Uniform request {} received PAID but status was {}",
                        req.getId(), req.getStatus());
                return;
            }
            req.setStatus(UniformRequestStatus.PAID);
            req.setPaymentId(evt.payment().getId());
            repo.save(req);
        });
    }
}
```

- [ ] **Step 5: Add `findByPaymentId` to repository + `paymentId` field wiring**

Either add `Optional<UniformRequest> findByPaymentId(Long id)` to `UniformRequestRepository`, or use `findByIdWithEagerGraph(...)` after matching on the Stripe session. The Plan 1 migration already includes a nullable `payment_id` column.

Alternative (cleaner): persist `uniformRequestId` from the Stripe session metadata on the Payment row (if there's a generic metadata field) and resolve it in the listener.

- [ ] **Step 6: Re-run test**

Run: `cd backend && ./mvnw -q -Dtest=UniformPaidListenerTest test`
Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add backend/src/main/java/com/dtached/uniform/application/event/UniformPaidListener.java \
        backend/src/main/java/com/dtached/uniform/infrastructure/repository/UniformRequestRepository.java \
        backend/src/test/java/com/dtached/uniform/application/event/UniformPaidListenerTest.java
git commit -m "feat(uniform-payment): transition QUOTED \u2192 PAID on PaymentFulfilled"
```

---

## Task 6: Coach checkout endpoint

**Files:**
- Create: `backend/src/main/java/com/dtached/uniform/api/dto/response/CoachCheckoutResponse.java`
- Modify: existing `PaymentController` (or create `UniformCheckoutController` under `com.dtached.uniform.api.controller`).
- Test: extend existing payment controller test OR `UniformCheckoutControllerTest`.

- [ ] **Step 1: Add route**

```java
// Inside PaymentController (or new UniformCheckoutController)
@PostMapping("/payments/checkout/uniform-request/{id}")
@PreAuthorize("isAuthenticated()")
public CheckoutSession checkoutUniformRequest(@PathVariable long id, Authentication auth) throws StripeException {
    return orchestrator.start(new CheckoutIntent.UniformRequestPayment(auth.getName(), id));
}
```

- [ ] **Step 2: Manual integration smoke (Stripe test mode)**

```bash
cd backend && ./mvnw spring-boot:run
```

```bash
# Obtain a coach JWT (any existing auth flow), then:
curl -X POST http://localhost:8080/api/payments/checkout/uniform-request/9 \
     -H "Authorization: Bearer $TOKEN"
# Expect: { "stripeSessionId": "...", "stripeUrl": "https://checkout.stripe.com/...", "amountCents": 65000, "currency": "CAD" }
```

Open the URL, pay with `4242 4242 4242 4242`, wait for the webhook, then:

```bash
curl http://localhost:8080/api/coach/uniform-requests/9 -H "Authorization: Bearer $TOKEN" | jq .status
# Expect: "PAID"
```

- [ ] **Step 3: Commit**

```bash
git add backend/src/main/java/com/dtached/payment/api/controller/PaymentController.java
git commit -m "feat(uniform-payment): coach checkout endpoint wired through orchestrator"
```

---

## Task 7: Frontend admin QuoteTab

**Files:**
- Create: `frontend/src/components/admin/uniforms/QuoteTab.tsx`
- Modify: `frontend/src/components/admin/uniforms/UniformRequestDrawer.tsx`
- Modify: `frontend/src/lib/api/uniform.ts` (add `sendQuote`)
- Modify: `frontend/src/lib/translations/uniform.ts` (add quote strings)
- Test: `frontend/src/test/components/uniforms/QuoteTab.test.tsx`

- [ ] **Step 1: Extend translations**

```ts
// uniform.ts — add:
'uniform.admin.quote.title': { fr: 'Devis', en: 'Quote' },
'uniform.admin.quote.amount': { fr: 'Montant (cents)', en: 'Amount (cents)' },
'uniform.admin.quote.currency': { fr: 'Devise', en: 'Currency' },
'uniform.admin.quote.notes': { fr: 'Notes / ventilation', en: 'Breakdown / notes' },
'uniform.admin.quote.send': { fr: 'Envoyer le devis', en: 'Send quote' },
'uniform.admin.quote.revised': { fr: 'Devis r\u00e9vis\u00e9', en: 'Quote revised' },
```

- [ ] **Step 2: Extend API**

```ts
// api/uniform.ts — add:
adminSendQuote: (id: number, body: { amountCents: number; currency: string; quoteNotes: string }) =>
  request<UniformRequestDto>('POST', `/admin/uniform-requests/${id}/quote`, { body: body as Record<string, unknown> }),
```

- [ ] **Step 3: Write failing component test**

```tsx
// QuoteTab.test.tsx
import { describe, it, expect, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { QuoteTab } from '../../../components/admin/uniforms/QuoteTab';

vi.mock('../../../lib/api', () => ({
  api: { uniforms: { adminSendQuote: vi.fn(async () => ({ id: 1, status: 'QUOTED' })) } },
}));
vi.mock('../../../lib/LanguageContext', () => ({ useLanguage: () => ({ t: (k: string) => k, language: 'en' }) }));

describe('QuoteTab', () => {
  it('submits quote with parsed cents', async () => {
    const onSaved = vi.fn();
    render(<QuoteTab request={{ id: 1, status: 'PENDING', quoteAmountCents: null, quoteCurrency: null } as any} onSaved={onSaved} />);
    fireEvent.change(screen.getByLabelText(/amount/i), { target: { value: '650.00' } });
    fireEvent.click(screen.getByRole('button', { name: /send/i }));
    await Promise.resolve();
    await Promise.resolve();
    expect(onSaved).toHaveBeenCalled();
  });
});
```

- [ ] **Step 4: Run — FAIL**

Run: `cd frontend && npm test -- QuoteTab`

- [ ] **Step 5: Implement**

```tsx
// QuoteTab.tsx
import React, { useState } from 'react';
import { useLanguage } from '../../../lib/LanguageContext';
import { api } from '../../../lib/api';
import type { UniformRequestDto } from '../../../lib/api/uniform';

interface Props { request: UniformRequestDto; onSaved: (r: UniformRequestDto) => void; }

export function QuoteTab({ request, onSaved }: Props) {
  const { t } = useLanguage();
  const [amount, setAmount] = useState(request.quoteAmountCents !== null ? (request.quoteAmountCents / 100).toFixed(2) : '');
  const [currency, setCurrency] = useState(request.quoteCurrency ?? 'CAD');
  const [notes, setNotes] = useState('');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const submit = async () => {
    const cents = Math.round(parseFloat(amount) * 100);
    if (!Number.isFinite(cents) || cents <= 0) { setError('Invalid amount'); return; }
    setSaving(true); setError(null);
    try {
      const saved = await api.uniforms.adminSendQuote(request.id, { amountCents: cents, currency, quoteNotes: notes });
      onSaved(saved);
    } catch (e) { setError((e as Error).message); } finally { setSaving(false); }
  };

  return (
    <div className="space-y-3">
      <h4 className="font-bold">{t('uniform.admin.quote.title')}</h4>
      <label className="block text-sm">
        {t('uniform.admin.quote.amount')}
        <input type="number" step="0.01" value={amount} onChange={(e) => setAmount(e.target.value)}
          aria-label="amount"
          className="mt-1 w-full bg-zinc-900/40 border border-zinc-800 rounded px-2 py-1" />
      </label>
      <label className="block text-sm">
        {t('uniform.admin.quote.currency')}
        <select value={currency} onChange={(e) => setCurrency(e.target.value)}
          className="mt-1 w-full bg-zinc-900/40 border border-zinc-800 rounded px-2 py-1">
          <option value="CAD">CAD</option><option value="USD">USD</option>
        </select>
      </label>
      <label className="block text-sm">
        {t('uniform.admin.quote.notes')}
        <textarea value={notes} onChange={(e) => setNotes(e.target.value)} rows={3}
          className="mt-1 w-full bg-zinc-900/40 border border-zinc-800 rounded px-2 py-1" />
      </label>
      {error && <p className="text-xs text-red-400">{error}</p>}
      <button type="button" disabled={saving} onClick={submit}
        className="px-4 py-2 rounded-md bg-yellow-500 text-black font-bold disabled:opacity-50">
        {request.quoteAmountCents !== null ? t('uniform.admin.quote.revised') : t('uniform.admin.quote.send')}
      </button>
    </div>
  );
}
```

- [ ] **Step 6: Wire into drawer**

```tsx
// UniformRequestDrawer.tsx — inside the 'status' tab panel (or a new 'quote' tab):
{tab === 'status' && (
  <div className="space-y-4">
    <QuoteTab request={request} onSaved={onChange} />
    {/* Plan 4 will add status-transition controls here */}
  </div>
)}
```

- [ ] **Step 7: Re-run test**

Run: `cd frontend && npm test -- QuoteTab`
Expected: PASS.

- [ ] **Step 8: Commit**

```bash
git add frontend/src/components/admin/uniforms/QuoteTab.tsx \
        frontend/src/components/admin/uniforms/UniformRequestDrawer.tsx \
        frontend/src/lib/api/uniform.ts \
        frontend/src/lib/translations/uniform.ts \
        frontend/src/test/components/uniforms/QuoteTab.test.tsx
git commit -m "feat(uniform-payment): admin quote tab + send/revise quote"
```

---

## Task 8: Frontend coach QuoteReviewScreen + Pay button

**Files:**
- Create: `frontend/src/components/coach/uniforms/QuoteReviewScreen.tsx`
- Modify: `frontend/src/components/coach/uniforms/UniformStatusCard.tsx`
- Modify: `frontend/src/lib/api/payment.ts` (add `checkoutUniformRequest`)
- Modify: `frontend/src/lib/translations/uniform.ts`

- [ ] **Step 1: Add payment API**

```ts
// payment.ts — add to paymentsApi:
checkoutUniformRequest: (id: number) =>
  request<{ stripeSessionId: string; stripeUrl: string }>('POST', `/payments/checkout/uniform-request/${id}`),
```

- [ ] **Step 2: Translations**

```ts
'uniform.status.quoted.body': { fr: 'Votre devis est pr\u00eat. Payez pour d\u00e9marrer la production.', en: 'Your quote is ready. Pay to start production.' },
'uniform.quote.pay_now': { fr: 'Payer maintenant', en: 'Pay now' },
'uniform.quote.decline': { fr: 'D\u00e9cliner', en: 'Decline' },
'uniform.quote.notes_label': { fr: 'Notes de l\u2019\u00e9quipe', en: 'Team notes' },
```

- [ ] **Step 3: Implement screen**

```tsx
// QuoteReviewScreen.tsx
import React, { useState } from 'react';
import { useLanguage } from '../../../lib/LanguageContext';
import { api } from '../../../lib/api';
import type { UniformRequestDto } from '../../../lib/api/uniform';

export function QuoteReviewScreen({ req }: { req: UniformRequestDto }) {
  const { t } = useLanguage();
  const [starting, setStarting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const pay = async () => {
    setStarting(true); setError(null);
    try {
      const { stripeUrl } = await api.payments.checkoutUniformRequest(req.id);
      window.location.href = stripeUrl;
    } catch (e) { setError((e as Error).message); setStarting(false); }
  };

  return (
    <div className="rounded-lg bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 p-5 space-y-4">
      <h3 className="font-black uppercase italic tracking-tighter">{t('uniform.status.quoted.title')}</h3>
      <p className="text-sm text-zinc-300">{t('uniform.status.quoted.body')}</p>
      <div className="text-3xl font-bold">
        ${(req.quoteAmountCents! / 100).toFixed(2)} {req.quoteCurrency}
      </div>
      {error && <p className="text-xs text-red-400">{error}</p>}
      <div className="flex gap-2">
        <button type="button" disabled={starting} onClick={pay}
          className="px-4 py-2 rounded-md bg-yellow-500 text-black font-bold disabled:opacity-50">
          {t('uniform.quote.pay_now')}
        </button>
        {/* Decline endpoint is optional v1; if omitted, remove this button */}
      </div>
    </div>
  );
}
```

- [ ] **Step 4: Swap into the status card**

```tsx
// UniformStatusCard.tsx — for QUOTED status, render QuoteReviewScreen instead of the stub:
if (req.status === 'QUOTED') return <QuoteReviewScreen req={req} />;
```

- [ ] **Step 5: Smoke**

```bash
cd frontend && npm run dev
```

Log in as coach, navigate to a QUOTED request \u2192 click "Pay now" \u2192 verify redirect to Stripe test URL \u2192 complete payment \u2192 webhook fires \u2192 return to `/coach?tab=uniforms` \u2192 status card now reads "Paid".

- [ ] **Step 6: Commit**

```bash
git add frontend/src/components/coach/uniforms/QuoteReviewScreen.tsx \
        frontend/src/components/coach/uniforms/UniformStatusCard.tsx \
        frontend/src/lib/api/payment.ts \
        frontend/src/lib/translations/uniform.ts
git commit -m "feat(uniform-payment): coach QuoteReviewScreen + Pay flow"
```

---

## Task 9: End-to-end PR

- [ ] **Step 1: Run full test suites**

Run: `cd backend && ./mvnw -q test`
Run: `cd frontend && npm test`
Expected: all PASS.

- [ ] **Step 2: Push + PR**

```bash
git push -u origin feat/101-uniform-request-quote-payment
gh pr create --title "feat(uniform): admin quote + Stripe payment (#101)" --body "$(cat <<'EOF'
## Summary
- Admin quotes via `/admin/uniform-requests/:id/quote`
- Coach pays via new `UniformRequestCheckoutStrategy` (dynamic amount)
- `PaymentFulfilled` listener transitions QUOTED \u2192 PAID
- Email on QUOTED + PAID
- Admin quote tab + coach quote-review screen with "Pay" button

## Test plan
- [ ] Backend unit: quote service + strategy + listener
- [ ] Backend smoke (Stripe test mode): checkout \u2192 webhook \u2192 PAID
- [ ] Frontend: admin enters quote \u2192 coach sees QUOTED \u2192 Pay flow
- [ ] Audit-trail entry for QUOTED and PAID transitions

Closes part of #101. Exports (factory PDF + roster CSV) in Plan 4.
EOF
)"
```

---

## Verification plan

1. **Unit**: `./mvnw -q -Dtest=UniformQuoteServiceTest,UniformRequestCheckoutStrategyTest,UniformPaidListenerTest,UniformQuoteControllerTest test` \u2014 all pass.
2. **Integration smoke**: with Stripe test keys, walk PENDING \u2192 QUOTED \u2192 checkout \u2192 card `4242` \u2192 webhook \u2192 DB row shows `status=PAID`, `payment_id` stamped, audit row present.
3. **Frontend**: Vitest covers QuoteTab + status-card routing; manual smoke confirms end-to-end.
4. **Rollback plan**: if the listener misfires, revert the `@EventListener` annotation \u2014 quote + payment still work; only the QUOTED \u2192 PAID flip is blocked until fixed.

---

## Self-review checklist

- [ ] `CheckoutIntent` sealed interface updated in both `permits` clause and a new record.
- [ ] New `UNIFORM_REQUEST` paymentType added to `CheckoutOrchestrator.paymentTypeFallback`.
- [ ] Stripe metadata includes `uniformRequestId` for easy cross-reference in the dashboard.
- [ ] Listener idempotent: second PAID event for the same payment is a no-op (status already PAID).
- [ ] AccessDeniedException raised if a non-submitting coach tries to pay someone else's quote.
- [ ] Revising a quote does not create a second `Payment` row (only NEW checkout sessions do).
- [ ] Email hooks for QUOTED + PAID follow the existing `@TransactionalEventListener(AFTER_COMMIT)` + `@Async` + `@Retry` pattern.
- [ ] Audit-log inserts are best-effort (wrapped in try/catch per CLAUDE.md).
