package com.dtached.event.port;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Event-owned read-side port for cross-domain callers that need to query
 * event / game / package data without importing
 * {@code event.infrastructure.repository..} or
 * {@code event.domain.entity..} directly.
 *
 * <p><strong>Scope.</strong> This port covers <em>service-layer</em> event
 * lookups: existence, narrow summaries, and the small-handful of aggregate
 * queries the admin dashboard, media gallery, and notification recipient
 * resolver actually consume. It also carries the checkout-oriented
 * read methods payment needs (replacing the retired inverted-ownership
 * {@code payment.port.EventGateway}).</p>
 *
 * <p><strong>What stays behind.</strong> JPA {@code @ManyToOne} relations
 * on entities (e.g. {@code Media.tournamentEvent},
 * {@code Payment.eventRegistrationId}) remain model-level mappings — they
 * are not service-layer lookups and the ACL does not replace them.</p>
 *
 * <p><strong>Enforcement.</strong> The
 * {@code com.dtached.architecture.EventAclTest} ArchUnit rule bans
 * cross-domain imports of {@code event.infrastructure.repository..} from
 * {@code admin.application.service..}, {@code media.application..}, and
 * {@code notification.application..}. If you need more than what's here,
 * add a port method — don't reach for the repository directly.</p>
 *
 * <p><strong>Design note.</strong> Keep this interface as narrow as the
 * caller set permits. Every new method is another obligation on the
 * adapter and another thing the ACL has to guard. If you're tempted to
 * add a cross-domain mutation method, stop — the port is for queries;
 * writes cross a different boundary.</p>
 */
public interface EventQueryPort {

    // ─── Generic event / game queries ────────────────────────────────

    /**
     * Existence check without hydrating the full {@code TournamentEvent}.
     */
    boolean existsEventById(Long eventId);

    /**
     * Resolve a public slug to an event id, honouring soft-delete.
     *
     * <p>Used by public read services (e.g. media galleries) that expose
     * events by slug but must not import {@code event.infrastructure.repository..}.
     * Returns empty when no live event exists with that slug.</p>
     */
    Optional<Long> findEventIdBySlug(String slug);

    /**
     * Existence check for a {@code Game} without hydrating it.
     *
     * <p>Used when a caller needs to reference a game via FK proxy and must
     * fail fast on a bad id rather than surfacing a DB constraint later.</p>
     */
    boolean existsGameById(Long gameId);

    /**
     * Fetch a narrow {@link EventSummary} read model.
     *
     * @return the summary, or empty if no event with that id exists (or
     *         has been soft-deleted — the adapter honours
     *         {@code @SQLRestriction("deleted_at IS NULL")}).
     */
    Optional<EventSummary> findEventSummaryById(Long eventId);

    /**
     * Count of non-archived events (soft-delete respected).
     *
     * <p>Used by {@code AdminDashboardService.getDashboardStats} for the
     * Overview "Events" KPI tile. Archived events are excluded so the
     * headline number reflects active programming only.</p>
     */
    long countEvents();

    /**
     * Count games in the given status.
     *
     * <p>Used by {@code AdminDashboardService} to populate
     * {@code activeGames} via {@code countByStatus("live")}.</p>
     */
    long countGamesByStatus(String status);

    /**
     * Banner URLs across every event, for orphaned-file cleanup.
     *
     * <p>The scheduled job only needs the referenced URLs — not the
     * events — so returning a flat list keeps the port surface narrow.
     * A {@code null} banner on an event is filtered out by the adapter.</p>
     */
    List<String> findAllEventBannerUrls();

    /**
     * Events with a registration deadline in the inclusive
     * {@code [from, to]} window AND status {@code "PUBLISHED"} — used by
     * {@code RecipientResolverService} to dispatch "deadline soon"
     * reminders.
     */
    List<EventDeadlineSummary> findEventsWithUpcomingDeadline(LocalDate from, LocalDate to);

    // ─── Payment-checkout read methods (migrated from EventGateway) ──

    /**
     * Load the flattened context required to build a Stripe checkout session
     * for the given registration.
     *
     * <p>The adapter uses a single {@code JOIN FETCH} to populate event, team,
     * and package in one round trip — replacing lazy-load hits in the old
     * PaymentService.</p>
     *
     * @param registrationId the {@code EventRegistration.id}
     * @param actingUserId   the user attempting checkout (used for audit trail
     *                       only — actual authorization is via
     *                       {@link #isTeamAuthorized})
     * @throws java.util.NoSuchElementException if the registration is missing
     */
    CheckoutContext loadCheckoutContext(long registrationId, long actingUserId);

    /**
     * Batched variant of {@link #loadCheckoutContext} — loads N contexts
     * in a single DB round trip.
     */
    List<CheckoutContext> loadCheckoutContexts(List<Long> registrationIds, long actingUserId);

    /**
     * Compute the price delta for upgrading a registration to a new package.
     */
    PackageQuote quotePackage(long packageId, long registrationId);

    // ─── Admin ops — K.6 schedule completion (issue #839) ───────────

    /**
     * Aggregate game scheduling counts grouped by event.
     *
     * <p>Returns rows of {@code {eventId, eventName, totalGames, scheduledGames}}.
     * A game counts as scheduled when its {@code startTime} is populated and its
     * {@code status} is not {@code 'postponed'} or {@code 'cancelled'}.
     * Games not linked to any event appear in a null-event bucket. Soft-deleted
     * games are excluded automatically.
     *
     * <p>Used by {@code AdminOperationsService.computeScheduleCompletion()} to
     * populate the {@code ScheduleCompletionDTO} in the ops overview endpoint.</p>
     */
    List<Object[]> scheduleCompletionByEvent();

    // ─── Admin ops — K.7 game status counts (issue #844) ────────────

    /**
     * Returns game status counts grouped by event.
     *
     * <p>Returns rows of
     * {@code {eventId, eventName, total, liveCount, finalCount, postponed, cancelled, scheduled}}.
     * A {@code LEFT JOIN} on the event association ensures null-event games appear
     * in a null-event bucket. Status comparisons are case-insensitive via
     * {@code UPPER(...)} to handle the mixed-case values written by different code
     * paths (entity default is lowercase {@code "scheduled"};
     * {@code GameStatusTransitionService} writes uppercase enum names).
     * Soft-deleted games are excluded automatically.
     *
     * <p>Used by {@code AdminOperationsService.computeGameStatusCounts()} to
     * populate the {@code GameStatusCountsDTO} in the ops overview endpoint.</p>
     */
    List<Object[]> gameStatusCountsByEvent();

    /**
     * Authorization cross-check: does the given user have ACTIVE staff access
     * to the given team? Admins always pass.
     *
     * <p>Technically a team/user check, but kept on the event port because
     * every existing caller also needs a {@code CheckoutContext} from the
     * same adapter in the same transaction. Duplicating it onto
     * {@code TeamQueryPort} is a follow-up once the checkout strategies
     * move entirely off event-domain data.</p>
     */
    boolean isTeamAuthorized(long userId, long teamId);
}
