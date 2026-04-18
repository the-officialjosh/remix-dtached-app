package com.dtached.team.port;

import java.util.Optional;

/**
 * Team-owned read-side port for cross-domain callers that need to query
 * team metadata without importing {@code team.infrastructure.repository..}
 * or {@code team.domain.entity..} directly.
 *
 * <p><strong>Scope.</strong> This port covers <em>service-layer</em> team
 * lookups (e.g. "does team {@code X} exist?", "what's team {@code X}'s
 * name?"). It deliberately does NOT replace JPA {@code @ManyToOne}
 * relations on entities like {@code Payment.team} or
 * {@code EventRegistration.team} — those are model-level mappings, not
 * service-layer lookups, and they stay on the {@code Team} entity.</p>
 *
 * <p><strong>Enforcement.</strong> The
 * {@code com.dtached.architecture.TeamAclTest} ArchUnit rule bans
 * cross-domain imports of {@code team.infrastructure.repository..} from
 * {@code payment.application..} and {@code registration.application..}.
 * If you need more than what's here, add a port method — don't reach for
 * the repository directly.</p>
 *
 * <p><strong>Design note.</strong> Keep this interface narrow. Every new
 * method is another obligation on the adapter and another thing the ACL
 * has to guard. If you're adding a fifth method, stop and reconsider
 * whether the caller should live inside the team module instead.</p>
 */
public interface TeamQueryPort {

    /**
     * Existence check without hydrating the full {@code Team} entity.
     *
     * <p>Preferred over {@link #findSummaryById(Long)} when the caller
     * only needs to know "is there a team with this id?" — avoids the
     * read model allocation.</p>
     */
    boolean existsById(Long teamId);

    /**
     * Fetch a narrow {@link TeamSummary} read model.
     *
     * @return the summary, or empty if no team with that id exists (or
     *         has been soft-deleted — the adapter honours
     *         {@code @SQLRestriction("deleted_at IS NULL")}).
     */
    Optional<TeamSummary> findSummaryById(Long teamId);
}
