package com.dtached.payment.api.controller;

import com.dtached.payment.api.controller.PaymentController;
import com.dtached.payment.domain.entity.PricingTier;
import com.dtached.payment.application.checkout.CheckoutIntent;
import com.dtached.payment.application.checkout.CheckoutOrchestrator;
import com.dtached.payment.application.checkout.CheckoutSession;
import com.dtached.payment.application.service.PaymentFulfillmentService;
import com.dtached.payment.application.service.PaymentQueryService;
import com.dtached.payment.application.service.PaymentService;
import com.stripe.exception.StripeException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.domain.entity.Player;

@ExtendWith(MockitoExtension.class)
class PaymentControllerTest {

    private MockMvc mockMvc;
    private static final UsernamePasswordAuthenticationToken PLAYER_AUTH =
            new UsernamePasswordAuthenticationToken("player@test.com", null, List.of());
    private static final UsernamePasswordAuthenticationToken COACH_AUTH =
            new UsernamePasswordAuthenticationToken("coach@test.com", null, List.of());

    @Mock private CheckoutOrchestrator orchestrator;
    @Mock private PaymentService paymentService;
    @Mock private PaymentFulfillmentService paymentFulfillmentService;
    @Mock private PaymentQueryService paymentQueryService;
    @Mock private com.dtached.payment.infrastructure.repository.StripeWebhookEventRepository stripeWebhookEventRepository;
    @InjectMocks private PaymentController controller;

    private static CheckoutSession session(String url) {
        return new CheckoutSession("cs_test_abc", url, 1L, 2500L, "CAD");
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new com.dtached.config.GlobalExceptionHandler())
                .build();
    }

    // ── Pricing Tiers ──

    @Test
    void getPricingTiers_shouldReturn200() throws Exception {
        PricingTier tier = new PricingTier();
        tier.setName("PLAYER_CARD");
        when(paymentQueryService.getPricingTiers()).thenReturn(List.of(tier));

        mockMvc.perform(get("/api/payments/tiers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("PLAYER_CARD"));
    }

    // ── Player Card Checkout ──

    @Test
    void checkoutPlayerCard_shouldReturn201() throws Exception {
        when(orchestrator.start(any(CheckoutIntent.PlayerCardSelf.class)))
                .thenReturn(session("https://stripe.com/pay"));

        mockMvc.perform(post("/api/payments/checkout/player-card").principal(PLAYER_AUTH))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.url").value("https://stripe.com/pay"));
    }

    @Test
    void checkoutPlayerCard_shouldReturn409OnIllegalState() throws Exception {
        // IllegalStateException (e.g. "Already purchased") maps to 409 Conflict
        // via GlobalExceptionHandler — semantically correct: it is a state conflict.
        when(orchestrator.start(any(CheckoutIntent.PlayerCardSelf.class)))
                .thenThrow(new IllegalStateException("Already purchased"));

        mockMvc.perform(post("/api/payments/checkout/player-card").principal(PLAYER_AUTH))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Already purchased"));
    }

    @Test
    void checkoutPlayerCard_shouldReturn502OnStripeError() throws Exception {
        when(orchestrator.start(any(CheckoutIntent.PlayerCardSelf.class)))
                .thenThrow(mock(StripeException.class));

        mockMvc.perform(post("/api/payments/checkout/player-card").principal(PLAYER_AUTH))
                .andExpect(status().isBadGateway());
    }

    // ── Player Card By Coach ──

    @Test
    void checkoutPlayerCardByCoach_shouldReturn201() throws Exception {
        when(orchestrator.start(any(CheckoutIntent.PlayerCardByCoach.class)))
                .thenReturn(session("https://stripe.com/pay"));

        mockMvc.perform(post("/api/payments/checkout/player-card-by-coach")
                        .principal(COACH_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playerId\":1}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.url").value("https://stripe.com/pay"));
    }

    @Test
    void checkoutPlayerCardByCoach_shouldReturn400WhenNoPlayerId() throws Exception {
        mockMvc.perform(post("/api/payments/checkout/player-card-by-coach")
                        .principal(COACH_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.playerId").value("playerId is required"));
    }

    // ── Team Entry Checkout ──

    @Test
    void checkoutTeamEntry_shouldReturn201() throws Exception {
        when(orchestrator.start(any(CheckoutIntent.TeamEntry.class)))
                .thenReturn(session("https://stripe.com/pay"));

        mockMvc.perform(post("/api/payments/checkout/team-entry")
                        .principal(COACH_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teamId\":1,\"eventRegistrationId\":5}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.url").value("https://stripe.com/pay"));
    }

    @Test
    void checkoutTeamEntry_shouldReturn400WhenNoTeamId() throws Exception {
        mockMvc.perform(post("/api/payments/checkout/team-entry")
                        .principal(COACH_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.teamId").value("teamId is required"));
    }

    // ── Uniform Request Checkout ──

    @Test
    void checkoutUniformRequest_shouldReturn201() throws Exception {
        when(orchestrator.start(any(CheckoutIntent.UniformRequestPayment.class)))
                .thenReturn(session("https://stripe.com/pay"));

        mockMvc.perform(post("/api/payments/checkout/uniform-request/9")
                        .principal(COACH_AUTH))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.url").value("https://stripe.com/pay"));
    }

    @Test
    void checkoutUniformRequest_shouldReturn409OnIllegalState() throws Exception {
        when(orchestrator.start(any(CheckoutIntent.UniformRequestPayment.class)))
                .thenThrow(new IllegalStateException("Uniform request is not quoted; status=DRAFT"));

        mockMvc.perform(post("/api/payments/checkout/uniform-request/9")
                        .principal(COACH_AUTH))
                .andExpect(status().isConflict());
    }

    // ── Player Event Checkout ──

    @Test
    void checkoutPlayerEvent_shouldReturn400AsUnsupported() throws Exception {
        // Deprecated endpoint — always returns 400 with a migration note.
        mockMvc.perform(post("/api/payments/checkout/player-event")
                        .principal(PLAYER_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventRegistrationId\":5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(
                        org.hamcrest.Matchers.containsString("no longer supported")));
    }

    @Test
    void checkoutPlayerEvent_shouldReturn400WhenNoRegId() throws Exception {
        mockMvc.perform(post("/api/payments/checkout/player-event")
                        .principal(PLAYER_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.eventRegistrationId").value("eventRegistrationId is required"));
    }

    // ── Webhook ──

    @Test
    void handleWebhook_shouldReturn200() throws Exception {
        mockMvc.perform(post("/api/payments/webhook")
                        .header("Stripe-Signature", "t=12345,v1=abc")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("{\"type\":\"checkout.session.completed\"}"))
                .andExpect(status().isOk())
                .andExpect(content().string("OK"));
        verify(paymentFulfillmentService).handleWebhook(anyString(), eq("t=12345,v1=abc"));
    }

    @Test
    void handleWebhook_shouldReturn400OnError() throws Exception {
        doThrow(new RuntimeException("Invalid signature"))
                .when(paymentFulfillmentService).handleWebhook(anyString(), anyString());

        mockMvc.perform(post("/api/payments/webhook")
                        .header("Stripe-Signature", "bad")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    // ── Payment History ──

    @Test
    void getMyPayments_shouldReturn200() throws Exception {
        when(paymentQueryService.getUserPayments("player@test.com")).thenReturn(List.of());

        mockMvc.perform(get("/api/payments/my").principal(PLAYER_AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void getAllPayments_shouldReturn200() throws Exception {
        when(paymentQueryService.getAllPayments()).thenReturn(List.of());

        mockMvc.perform(get("/api/payments/admin/all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void getRevenueSummary_shouldReturn200() throws Exception {
        when(paymentQueryService.getRevenueSummary()).thenReturn(Map.of("total", 50000));

        mockMvc.perform(get("/api/payments/admin/revenue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(50000));
    }
}
