package com.dtached.coach.application.service;

import com.dtached.coach.api.response.CoachTeamRegistrationsResponse;
import com.dtached.registration.application.service.RegistrationService;
import com.dtached.registration.domain.value.RegistrationView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Coach-facing read surface that wraps {@link RegistrationService#listForTeam} to
 * attach a per-team payment summary (total / paid / pending / failed / refunded)
 * and optionally filter to a single {@code paymentStatus}.
 *
 * <p>The underlying {@code TeamView} already carries {@code paymentStatus},
 * so no schema work is required — this is purely a presentation aggregate so
 * the coach dashboard can render status badges, a summary card, and a filter
 * without the frontend needing to reduce a list itself. Issue #846.
 */
@Service
@RequiredArgsConstructor
public class CoachEventRegistrationService {

    private final RegistrationService registrationService;

    @Transactional(readOnly = true)
    public CoachTeamRegistrationsResponse listForTeam(Long teamId,
                                                      String actorEmail,
                                                      String paymentStatusFilter) {
        List<RegistrationView.TeamView> all = registrationService.listForTeam(teamId, actorEmail);
        CoachTeamRegistrationsResponse.Summary summary = summarize(all);

        List<RegistrationView.TeamView> filtered;
        if (paymentStatusFilter == null || paymentStatusFilter.isBlank()) {
            filtered = all;
        } else {
            String wanted = normalize(paymentStatusFilter);
            filtered = all.stream()
                    .filter(v -> wanted.equals(normalize(v.paymentStatus())))
                    .toList();
        }
        return new CoachTeamRegistrationsResponse(filtered, summary);
    }

    private static CoachTeamRegistrationsResponse.Summary summarize(List<RegistrationView.TeamView> views) {
        int total = views.size();
        int paid = 0;
        int pending = 0;
        int failed = 0;
        int refunded = 0;
        for (RegistrationView.TeamView v : views) {
            String status = normalize(v.paymentStatus());
            switch (status) {
                case "COMPLETED", "PAID", "SUCCEEDED" -> paid++;
                case "PENDING" -> pending++;
                case "FAILED" -> failed++;
                case "REFUNDED", "PARTIALLY_REFUNDED" -> refunded++;
                default -> { /* unknown / missing — count only toward total */ }
            }
        }
        return new CoachTeamRegistrationsResponse.Summary(total, paid, pending, failed, refunded);
    }

    private static String normalize(String status) {
        return status == null ? "" : status.toUpperCase(Locale.ROOT);
    }
}
