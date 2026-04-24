package com.dtached.media.infrastructure.repository;

import com.dtached.media.domain.entity.Media;
import com.dtached.media.domain.entity.MediaTag;
import com.dtached.media.domain.entity.MediaTagEntityType;
import com.dtached.media.domain.entity.MediaVisibility;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MediaTagRepository extends JpaRepository<MediaTag, Long> {

    List<MediaTag> findByMedia_Id(Long mediaId);

    List<MediaTag> findByEntityTypeAndEntityId(MediaTagEntityType entityType, Long entityId);

    boolean existsByMedia_IdAndEntityTypeAndEntityId(Long mediaId,
                                                      MediaTagEntityType entityType,
                                                      Long entityId);

    /**
     * Hydrate the set of {@link Media} rows that carry a tag for the given
     * (entityType, entityId) pair. Uses a JPQL join via the polymorphic
     * {@code MediaTag.media} association so the DB honours the media FK path
     * (soft-delete filters on Media, if any, flow through the association).
     */
    @Query("SELECT DISTINCT t.media FROM MediaTag t "
            + "WHERE t.entityType = :entityType AND t.entityId = :entityId")
    List<Media> findMediaByEntity(@Param("entityType") MediaTagEntityType entityType,
                                   @Param("entityId") Long entityId);

    /**
     * Paginated fetch of published media tagged to a given entity. Used by
     * {@code PublicMediaController} (issue #796). Filters on
     * {@link Media#getVisibility()} so drafts never leak to the public gallery.
     * (Media does not currently support soft delete; when added, extend the
     * predicate here — see G.1 audit doc.)
     */
    @Query(value = "SELECT m FROM Media m "
            + "WHERE m.visibility = :visibility "
            + "AND EXISTS (SELECT 1 FROM MediaTag t "
            + "            WHERE t.media = m AND t.entityType = :entityType AND t.entityId = :entityId)",
           countQuery = "SELECT COUNT(m) FROM Media m "
            + "WHERE m.visibility = :visibility "
            + "AND EXISTS (SELECT 1 FROM MediaTag t "
            + "            WHERE t.media = m AND t.entityType = :entityType AND t.entityId = :entityId)")
    Page<Media> findPublicMediaByEntity(@Param("entityType") MediaTagEntityType entityType,
                                         @Param("entityId") Long entityId,
                                         @Param("visibility") MediaVisibility visibility,
                                         Pageable pageable);
}
