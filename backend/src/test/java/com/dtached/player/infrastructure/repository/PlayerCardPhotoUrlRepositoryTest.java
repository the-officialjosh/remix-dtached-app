package com.dtached.player.infrastructure.repository;

import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.enums.AuthProvider;
import com.dtached.player.domain.entity.Player;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Round-trip test for the {@code card_photo_url} column re-introduced by
 * V126 (issue #933). Confirms the entity field maps to the right column
 * and that null is preserved (the dual-photo design — see V76/V77 — relies
 * on {@code cardPhotoUrl} being nullable so the frontend can fall back to
 * {@link Player#getPhotoUrl()}).
 *
 * <p>Flyway is disabled per-class because the production migrations use
 * PostgreSQL-only syntax that H2 rejects — Hibernate creates the schema
 * from entity metadata instead. See {@link PlayerRepositoryTest} for the
 * canonical pattern.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class PlayerCardPhotoUrlRepositoryTest {

    @Autowired private TestEntityManager em;

    @Test
    void cardPhotoUrl_roundTripsAndIsIndependentOfPhotoUrl() {
        User user = em.persist(User.builder()
                .email("dual@example.com")
                .authProvider(AuthProvider.LOCAL)
                .build());
        Player saved = em.persist(Player.builder()
                .user(user)
                .firstName("Dual")
                .lastName("Photos")
                .photoUrl("https://example.com/headshot.jpg")
                .cardPhotoUrl("https://example.com/action-shot.jpg")
                .build());
        em.flush();
        em.clear();

        Player found = em.find(Player.class, saved.getId());

        assertThat(found.getPhotoUrl()).isEqualTo("https://example.com/headshot.jpg");
        assertThat(found.getCardPhotoUrl()).isEqualTo("https://example.com/action-shot.jpg");
    }

    @Test
    void cardPhotoUrl_nullable_whenOnlyProfilePhotoSet() {
        User user = em.persist(User.builder()
                .email("only-profile@example.com")
                .authProvider(AuthProvider.LOCAL)
                .build());
        Player saved = em.persist(Player.builder()
                .user(user)
                .firstName("Only")
                .lastName("Profile")
                .photoUrl("https://example.com/headshot.jpg")
                .build());
        em.flush();
        em.clear();

        Player found = em.find(Player.class, saved.getId());

        assertThat(found.getPhotoUrl()).isNotNull();
        assertThat(found.getCardPhotoUrl()).isNull();
    }
}
