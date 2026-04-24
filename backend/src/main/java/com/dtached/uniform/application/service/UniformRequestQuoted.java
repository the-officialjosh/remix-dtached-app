package com.dtached.uniform.application.service;

import com.dtached.uniform.domain.enums.UniformRequestStatus;

/**
 * Emitted when an admin sends or revises a quote on a uniform request
 * (issue #101, Plan 3).
 *
 * <p>Listeners: {@code UniformEmailListener#onQuoted} sends the coach a
 * "quote ready" email.</p>
 *
 * @param uniformRequestId the request whose quote was updated
 * @param previousStatus   status before the transition (PENDING or QUOTED)
 * @param quotedByUserId   id of the admin who sent the quote
 */
public record UniformRequestQuoted(
        long uniformRequestId,
        UniformRequestStatus previousStatus,
        long quotedByUserId) {}
