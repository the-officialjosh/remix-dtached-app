package com.dtached.dtached.controller;

import com.dtached.dtached.model.PricingTier;
import com.dtached.dtached.service.PaymentFulfillmentService;
import com.dtached.dtached.service.PaymentQueryService;
import com.dtached.dtached.service.PaymentService;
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

@ExtendWith(MockitoExtension.class)
class PaymentControllerTest {

    private MockMvc mockMvc;
    private static final UsernamePasswordAuthenticationToken PLAYER_AUTH =
            new UsernamePasswordAuthenticationToken("player@test.com", null, List.of());
    private static final UsernamePasswordAuthenticationToken COACH_AUTH =
            new UsernamePasswordAuthenticationToken("coach@test.com", null, List.of());

    @Mock private PaymentService paymentService;
    @Mock private PaymentFulfillmentService paymentFulfillmentService;
    @Mock private PaymentQueryService paymentQueryService;
    @InjectMocks private PaymentController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new com.dtached.dtached.config.GlobalExceptionHandler())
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
    void checkoutPlayerCard_shouldReturn200() throws Exception {
        when(paymentService.createPlayerCardCheckout("player@test.com"))
                .thenReturn(Map.of("url", "https://stripe.com/pay"));

        mockMvc.perform(post("/api/payments/checkout/player-card").principal(PLAYER_AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("https://stripe.com/pay"));
    }

    @Test
    void checkoutPlayerCard_shouldReturn400OnIllegalState() throws Exception {
        when(paymentService.createPlayerCardCheckout("player@test.com"))
                .thenThrow(new IllegalStateException("Already purchased"));

        mockMvc.perform(post("/api/payments/checkout/player-card").principal(PLAYER_AUTH))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Already purchased"));
    }

    @Test
    void checkoutPlayerCard_shouldReturn502OnStripeError() throws Exception {
        when(paymentService.createPlayerCardCheckout("player@test.com"))
                .thenThrow(mock(StripeException.class));

        mockMvc.perform(post("/api/payments/checkout/player-card").principal(PLAYER_AUTH))
                .andExpect(status().isBadGateway());
    }

    // ── Player Card By Coach ──

    @Test
    void checkoutPlayerCardByCoach_shouldReturn200() throws Exception {
        when(paymentService.createPlayerCardCheckoutByCoach("coach@test.com", 1L))
                .thenReturn(Map.of("url", "https://stripe.com/pay"));

        mockMvc.perform(post("/api/payments/checkout/player-card-by-coach")
                        .principal(COACH_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playerId\":1}"))
                .andExpect(status().isOk())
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
    void checkoutTeamEntry_shouldReturn200() throws Exception {
        when(paymentService.createTeamEntryCheckout(eq("coach@test.com"), eq(1L), any()))
                .thenReturn(Map.of("url", "https://stripe.com/pay"));

        mockMvc.perform(post("/api/payments/checkout/team-entry")
                        .principal(COACH_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teamId\":1}"))
                .andExpect(status().isOk())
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

    // ── Player Event Checkout ──

    @Test
    void checkoutPlayerEvent_shouldReturn200() throws Exception {
        when(paymentService.createPlayerEventCheckout("player@test.com", 5L))
                .thenReturn(Map.of("url", "https://stripe.com/pay"));

        mockMvc.perform(post("/api/payments/checkout/player-event")
                        .principal(PLAYER_AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventRegistrationId\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("https://stripe.com/pay"));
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
