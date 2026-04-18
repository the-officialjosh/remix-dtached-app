package com.dtached.payment.port;

import java.util.List;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;

/**
 * Payment-owned read-side port into the Event bounded context.
 *
 * <p><strong>Dependency direction:</strong> Payment defines this interface;
 * Event provides the adapter. Payment MUST NOT import any
 * {@code com.dtached.event..} or {@code com.dtached.model.{EventRegistration,
 * EventPackage, TournamentEvent}} types — only port DTOs.</p>
 *
 * <p>Enforced by ArchUnit — see {@code PaymentEventAclTest}.</p>
 *
 * <p>This port is deliberately narrow: it answers the three questions the
 * checkout layer needs to make a decision, and nothing else.</p>
 */
public interface EventGateway {

    /**
     * Load the flattened context required to build a Stripe checkout session
     * for the given registration.
     *
     * <p>The adapter uses a single {@code JOIN FETCH} to populate event, team,
     * and package in one round trip — replacing 3-4 lazy-load hits in the old
     * PaymentService.</p>
     *
     * @param registrationId the {@code EventRegistration.id}
     * @param actingUserId   the user attempting checkout (used for audit trail
     *                       only — actual authorization is via
     *                       {@link #isTeamAuthorized})
     * @return hydrated {@link CheckoutContext}
     * @throws java.util.NoSuchElementException if the registration is missing
     */
    CheckoutContext loadCheckoutContext(long registrationId, long actingUserId);

    /**
     * Batched variant of {@link #loadCheckoutContext} for bulk checkout — loads
     * N contexts in a single DB round trip.
     *
     * <p>The adapter issues one {@code JOIN FETCH ... WHERE id IN (?)} query,
     * cutting {@code N} loads to 1. Used by the bulk-coach flow so a coach
     * paying for 10 team-entry registrations hits the DB once, not ten
     * times.</p>
     *
     * <p>Any registration id that does not resolve to a row is silently
     * omitted from the result — authorization/existence checks are the
     * caller's responsibility, same as {@code findAllById}. If order matters,
     * callers should index the result by
     * {@link CheckoutContext#registrationId()}.</p>
     *
     * @param registrationIds the registration ids to load; empty list returns
     *                        an empty list without issuing a query
     * @param actingUserId    the user attempting checkout (audit trail only —
     *                        authorization is via {@link #isTeamAuthorized})
     * @return hydrated contexts; may be smaller than {@code registrationIds}
     *         if some ids are missing
     */
    List<CheckoutContext> loadCheckoutContexts(List<Long> registrationIds, long actingUserId);

    /**
     * Compute the price delta for upgrading a registration to a new package.
     *
     * <p>The adapter validates:</p>
     * <ul>
     *     <li>the new package exists</li>
     *     <li>the new package has {@code scope = "TEAM"}</li>
     *     <li>the new package belongs to the same event as the registration</li>
     *     <li>the new package is strictly more expensive than the current one</li>
     * </ul>
     *
     * @param packageId      the target package id
     * @param registrationId the registration being upgraded
     * @return a {@link PackageQuote} with positive {@code differenceCents}
     * @throws IllegalStateException if any of the validations above fail
     */
    PackageQuote quotePackage(long packageId, long registrationId);

    /**
     * Authorization cross-check: does the given user have ACTIVE staff access
     * to the given team?
     *
     * <p>Admins always pass. Non-admins must have an ACTIVE
     * {@code TeamStaff} row. Kept in the Event module because that's where
     * {@code TeamStaffRepository} lives.</p>
     *
     * @param userId the acting user's id
     * @param teamId the team being operated on
     * @return {@code true} iff the user may manage the team
     */
    boolean isTeamAuthorized(long userId, long teamId);
}
