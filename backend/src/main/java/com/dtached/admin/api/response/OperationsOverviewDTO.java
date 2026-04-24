package com.dtached.admin.api.response;

import lombok.Builder;
import lombok.Data;

/**
 * Envelope for the admin operations overview dashboard (issue #799).
 *
 * <p>Each field corresponds to a separate analytics widget on the admin
 * ops page. Fields populated by in-flight work (payments, schedule, games,
 * check-in, media, performers) remain {@code null} until their owning
 * feature group lands — frontend renders them as "coming soon" placeholders.
 */
@Data
@Builder
public class OperationsOverviewDTO {

    /** Registration counts by event/division (K.2, issue #815). */
    private RegistrationCountsDTO registrations;

    /** Team onboarding approval pipeline (K.3, issue #821). */
    private TeamOnboardingCountsDTO teams;

    /** Roster completion widget (K.4, issue #828). */
    private RosterCompletionDTO roster;

    /** Payments &amp; card status (K.5, issue #834). */
    private PaymentCompletionDTO payments;

    /** Schedule completion (K.6, issue #839). */
    private ScheduleCompletionDTO schedule;

    /** Games live/final/scheduled by status (K.7, issue #844). */
    private GameStatusCountsDTO games;

    /** Check-in progress (K.8). Populated when H-group lands. */
    private Object checkin;

    /** Media upload/publish counts (K.9). Populated when G-group lands. */
    private Object media;

    /** Top performers (K.10). Populated when E-group lands. */
    private Object performers;
}
