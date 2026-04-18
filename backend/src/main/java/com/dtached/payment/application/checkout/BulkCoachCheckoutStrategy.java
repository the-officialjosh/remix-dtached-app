package com.dtached.payment.application.checkout;

import com.dtached.payment.domain.entity.Payment;
import com.dtached.player.domain.entity.Player;
import com.dtached.payment.domain.entity.PricingTier;
import com.dtached.team.domain.entity.Team;
import com.dtached.auth.domain.entity.User;
import com.dtached.event.port.CheckoutContext;
import com.dtached.event.port.EventQueryPort;
import com.dtached.event.port.PackageSnapshot;
import com.dtached.event.port.RegistrationPaymentStatus;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.auth.application.service.UserService;
import com.stripe.param.checkout.SessionCreateParams;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * {@link CheckoutStrategy} for {@link CheckoutIntent.BulkCoach} — a coach
 * paying for multiple items in one Stripe session: any number of player cards
 * plus any number of team-entry registrations.
 *
 * <p>Migrated from {@code PaymentService.createBulkCoachCheckout}. Items that
 * are already paid or verified are skipped silently (matching the legacy
 * behaviour); if that leaves the bag empty, the strategy throws
 * {@link IllegalStateException} so the caller sees a useful error.</p>
 *
 * <p>settle() is a no-op at the composite level — the individual per-item
 * strategies handle their own fulfillment, driven by the
 * {@code paymentType} on each row. {@link CheckoutOrchestrator} dispatches
 * per-payment so this branch is never called for bulk rows.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BulkCoachCheckoutStrategy
        implements CheckoutStrategy<CheckoutIntent.BulkCoach> {

    private final UserService userService;
    private final PlayerRepository playerRepository;
    private final PricingResolver pricingResolver;
    private final EventQueryPort eventQueryPort;
    private final StripeSessionGateway stripe;
    private final TeamRepository teamRepository;

    @Override
    public Class<CheckoutIntent.BulkCoach> intentType() {
        return CheckoutIntent.BulkCoach.class;
    }

    @Override
    public ResolvedCheckout resolve(CheckoutIntent.BulkCoach intent) {
        User coach = userService.findByEmail(intent.actorEmail());

        SessionCreateParams.Builder builder = stripe.baseBuilder(intent.actorEmail())
                .putAllMetadata(IntentEnvelope.encode(intent, coach.getId()));

        List<Payment> drafts = new ArrayList<>();
        long totalCents = 0;
        StringBuilder descParts = new StringBuilder();

        // ── Player cards ──
        totalCents += appendCardLines(intent.playerCardPlayerIds(), coach, builder, drafts, descParts);

        // ── Event entries ──
        totalCents += appendEntryLines(intent.eventRegistrationIds(), coach, builder, drafts, descParts);

        if (drafts.isEmpty() || totalCents == 0) {
            throw new IllegalStateException(
                    "No items to pay for. All selected items may already be paid.");
        }

        log.info("BULK CHECKOUT resolved: {} items, total {}c — {}",
                drafts.size(), totalCents, descParts);

        // Currency is always CAD across the app — but we take it from the
        // first draft so mixed-currency (future) stays consistent.
        String currency = drafts.get(0).getCurrency();
        return new ResolvedCheckout(builder.build(), drafts, totalCents, currency);
    }

    private long appendCardLines(List<Long> playerIds,
                                 User coach,
                                 SessionCreateParams.Builder builder,
                                 List<Payment> drafts,
                                 StringBuilder descParts) {
        if (playerIds.isEmpty()) return 0L;
        PricingTier tier = pricingResolver.requireTier(PricingTierCode.PLAYER_CARD);
        long running = 0L;

        // Batch load: one DB round trip instead of N (issue #379).
        Map<Long, Player> playersById = playerRepository.findAllById(playerIds).stream()
                .collect(Collectors.toMap(Player::getId, Function.identity()));

        for (Long playerId : playerIds) {
            Player player = playersById.get(playerId);
            if (player == null) {
                throw new RuntimeException("Player not found: " + playerId);
            }

            if (Boolean.TRUE.equals(player.getIsVerified())) continue;
            if (player.getTeam() == null) {
                throw new IllegalStateException("Player is not on a team");
            }

            Team playerTeam = player.getTeam();
            Long playerTeamId = playerTeam.getId();
            if (!eventQueryPort.isTeamAuthorized(coach.getId(), playerTeamId)) {
                throw new AccessDeniedException(
                        "You are not authorized to manage team " + playerTeamId);
            }

            builder.addLineItem(SessionCreateParams.LineItem.builder()
                    .setQuantity(1L)
                    .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                            .setCurrency(tier.getCurrency().toLowerCase())
                            .setUnitAmount((long) tier.getPriceCents())
                            .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                    .setName("Player Card — "
                                            + player.getFirstName() + " " + player.getLastName())
                                    .setDescription("Verified player status")
                                    .build())
                            .build())
                    .build());

            drafts.add(Payment.builder()
                    .user(coach)
                    .player(player)
                    .team(playerTeam)
                    .pricingTier(tier)
                    .amountCents(tier.getPriceCents())
                    .currency(tier.getCurrency())
                    .status("PENDING")
                    .paymentType("PLAYER_CARD_BY_COACH")
                    .description("Player Card — "
                            + player.getFirstName() + " " + player.getLastName() + " (Paid by team)")
                    .build());

            running += tier.getPriceCents();

            if (descParts.length() > 0) descParts.append(", ");
            descParts.append("Card: ").append(player.getFirstName());
        }
        return running;
    }

    private long appendEntryLines(List<Long> eventRegistrationIds,
                                  User coach,
                                  SessionCreateParams.Builder builder,
                                  List<Payment> drafts,
                                  StringBuilder descParts) {
        if (eventRegistrationIds.isEmpty()) return 0L;
        long running = 0L;

        // Batch load: one DB round trip instead of N (issue #379).
        Map<Long, CheckoutContext> ctxById = eventQueryPort
                .loadCheckoutContexts(eventRegistrationIds, coach.getId()).stream()
                .collect(Collectors.toMap(CheckoutContext::registrationId, Function.identity()));

        // Batch load teams once: Team entity refs are required on Payment rows
        // now (issue #238). Collect team ids from all contexts first.
        List<Long> teamIds = ctxById.values().stream()
                .map(CheckoutContext::teamId)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, Team> teamsById = teamRepository.findAllById(teamIds).stream()
                .collect(Collectors.toMap(Team::getId, Function.identity()));

        for (Long regId : eventRegistrationIds) {
            CheckoutContext entryCtx = ctxById.get(regId);
            if (entryCtx == null) {
                throw new java.util.NoSuchElementException(
                        "EventRegistration not found: " + regId);
            }
            if (!eventQueryPort.isTeamAuthorized(coach.getId(), entryCtx.teamId())) {
                throw new AccessDeniedException(
                        "You are not authorized to manage team " + entryCtx.teamId());
            }

            if (entryCtx.paymentStatus() == RegistrationPaymentStatus.PAID) continue;

            PackageSnapshot pkg = entryCtx.selectedPackage();
            if (pkg == null) {
                throw new IllegalStateException(
                        "Event registration requires a package selection. No entryFee fallback.");
            }
            long lineTotal = pkg.priceCents();
            String lineDesc = pkg.name() + " — " + entryCtx.eventName() + " — " + entryCtx.teamName();

            builder.addLineItem(SessionCreateParams.LineItem.builder()
                    .setQuantity(1L)
                    .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                            .setCurrency(entryCtx.currency().toLowerCase())
                            .setUnitAmount(lineTotal)
                            .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                    .setName(entryCtx.eventName() + " — Team Entry")
                                    .setDescription(lineDesc)
                                    .build())
                            .build())
                    .build());

            Team entryTeam = teamsById.get(entryCtx.teamId());
            if (entryTeam == null) {
                throw new IllegalStateException(
                        "Team not found: " + entryCtx.teamId());
            }

            drafts.add(Payment.builder()
                    .user(coach)
                    .team(entryTeam)
                    .amountCents((int) lineTotal)
                    .currency(entryCtx.currency())
                    .status("PENDING")
                    .paymentType("TEAM_ENTRY")
                    .description(lineDesc)
                    .eventRegistrationId(regId)
                    .build());

            running += lineTotal;

            if (descParts.length() > 0) descParts.append(", ");
            descParts.append(entryCtx.eventName()).append(": ").append(lineDesc);
        }
        return running;
    }

    @Override
    public void settle(Payment payment, String stripeSessionId, Map<String, String> stripeMetadata) {
        // Individual per-payment-type settlement runs inside the orchestrator
        // (which dispatches per-row). A bulk-level settle has nothing to add
        // — the per-row strategies own the side effects.
        log.debug("BulkCoach settle (no-op at composite level) for payment {}", payment.getId());
    }
}
