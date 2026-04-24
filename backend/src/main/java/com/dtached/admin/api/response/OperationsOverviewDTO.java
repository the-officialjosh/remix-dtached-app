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

    /** Payments & card status (K.5). Populated when I-group lands. */
    private Object payments;

    /** Schedule completion (K.6). Populated when A-group lands. */
    private Object schedule;

    /** Games live/final (K.7). Populated when A + C land. */
    private Object games;

    /** Check-in progress (K.8). Populated when H-group lands. */
    private Object checkin;

    /** Media upload/publish counts (K.9). Populated when G-group lands. */
    private Object media;

    /** Top performers (K.10). Populated when E-group lands. */
    private Object performers;
}
