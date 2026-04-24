package com.dtached.media.infrastructure.repository;

import com.dtached.media.domain.entity.Media;
import com.dtached.media.domain.entity.MediaTag;
import com.dtached.media.domain.entity.MediaTagEntityType;
import com.dtached.media.domain.entity.MediaVisibility;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.TestPropertySource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice test for {@link MediaTagRepository} — issue #793.
 *
 * <p>Validates the custom {@code findMediaByEntity} JPQL (polymorphic lookup
 * across entity_type/entity_id) and the composite-uniqueness helper.
 *
 * <p>Flyway disabled because V93 uses PostgreSQL-only syntax (NOW(), BIGSERIAL)
 * that H2 rejects — Hibernate builds the schema from entities instead.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class MediaTagRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private MediaTagRepository repository;

    @Test
    void findMediaByEntity_returnsOnlyMatchingTaggedMedia() {
        Media a = em.persist(Media.builder().url("https://cdn/a.jpg").build());
        Media b = em.persist(Media.builder().url("https://cdn/b.jpg").build());
        Media unrelated = em.persist(Media.builder().url("https://cdn/c.jpg").build());

        em.persist(MediaTag.builder().media(a).entityType(MediaTagEntityType.EVENT).entityId(1L).build());
        em.persist(MediaTag.builder().media(b).entityType(MediaTagEntityType.EVENT).entityId(1L).build());
        em.persist(MediaTag.builder().media(unrelated).entityType(MediaTagEntityType.TEAM).entityId(1L).build());
        em.persist(MediaTag.builder().media(a).entityType(MediaTagEntityType.EVENT).entityId(2L).build());

        em.flush();
        em.clear();

        List<Media> results = repository.findMediaByEntity(MediaTagEntityType.EVENT, 1L);
        assertThat(results).extracting(Media::getUrl)
                .containsExactlyInAnyOrder("https://cdn/a.jpg", "https://cdn/b.jpg");
    }

    @Test
    void existsByMedia_IdAndEntityTypeAndEntityId_detectsDuplicate() {
        Media m = em.persist(Media.builder().url("https://cdn/x.jpg").build());
        em.persist(MediaTag.builder()
                .media(m)
                .entityType(MediaTagEntityType.PLAYER)
                .entityId(42L)
                .build());
        em.flush();

        assertThat(repository.existsByMedia_IdAndEntityTypeAndEntityId(
                m.getId(), MediaTagEntityType.PLAYER, 42L)).isTrue();
        assertThat(repository.existsByMedia_IdAndEntityTypeAndEntityId(
                m.getId(), MediaTagEntityType.PLAYER, 43L)).isFalse();
        assertThat(repository.existsByMedia_IdAndEntityTypeAndEntityId(
                m.getId(), MediaTagEntityType.TEAM, 42L)).isFalse();
    }

    @Test
    void findPublicMediaByEntity_returnsOnlyPublicAndRespectsPagination() {
        Media draft = em.persist(Media.builder()
                .url("https://cdn/draft.jpg").visibility(MediaVisibility.DRAFT).build());
        Media pub1 = em.persist(Media.builder()
                .url("https://cdn/pub1.jpg").visibility(MediaVisibility.PUBLIC).build());
        Media pub2 = em.persist(Media.builder()
                .url("https://cdn/pub2.jpg").visibility(MediaVisibility.PUBLIC).build());
        Media unlisted = em.persist(Media.builder()
                .url("https://cdn/unlisted.jpg").visibility(MediaVisibility.UNLISTED).build());

        em.persist(MediaTag.builder().media(draft).entityType(MediaTagEntityType.EVENT).entityId(5L).build());
        em.persist(MediaTag.builder().media(pub1).entityType(MediaTagEntityType.EVENT).entityId(5L).build());
        em.persist(MediaTag.builder().media(pub2).entityType(MediaTagEntityType.EVENT).entityId(5L).build());
        em.persist(MediaTag.builder().media(unlisted).entityType(MediaTagEntityType.EVENT).entityId(5L).build());

        em.flush();
        em.clear();

        Page<Media> firstPage = repository.findPublicMediaByEntity(
                MediaTagEntityType.EVENT, 5L, MediaVisibility.PUBLIC,
                PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "id")));

        assertThat(firstPage.getTotalElements()).isEqualTo(2);
        assertThat(firstPage.getTotalPages()).isEqualTo(2);
        assertThat(firstPage.getContent()).extracting(Media::getVisibility)
                .containsOnly(MediaVisibility.PUBLIC);
    }

    @Test
    void findByEntityTypeAndEntityId_scopesByBothColumns() {
        Media m = em.persist(Media.builder().url("https://cdn/y.jpg").build());
        em.persist(MediaTag.builder().media(m).entityType(MediaTagEntityType.GAME).entityId(10L).build());
        em.persist(MediaTag.builder().media(m).entityType(MediaTagEntityType.DIVISION).entityId(10L).build());
        em.flush();
        em.clear();

        List<MediaTag> gameTags = repository.findByEntityTypeAndEntityId(
                MediaTagEntityType.GAME, 10L);
        assertThat(gameTags).hasSize(1)
                .first()
                .extracting(MediaTag::getEntityType)
                .isEqualTo(MediaTagEntityType.GAME);
    }
}
