package com.dtached.uniform.infrastructure.repository;

import com.dtached.uniform.domain.entity.UniformTemplate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class UniformTemplateRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private UniformTemplateRepository repository;

    @Test
    void findByActiveTrueOrderByDisplayOrderAsc_returnsOnlyActiveSortedByOrder() {
        em.persist(UniformTemplate.builder()
                .code("STANDARD_A").displayName("A").displayOrder(1).active(true).build());
        em.persist(UniformTemplate.builder()
                .code("STANDARD_B").displayName("B").displayOrder(2).active(false).build());
        em.persist(UniformTemplate.builder()
                .code("STANDARD_C").displayName("C").displayOrder(3).active(true).build());
        em.flush();
        em.clear();

        List<UniformTemplate> result = repository.findByActiveTrueOrderByDisplayOrderAsc();

        assertThat(result).extracting(UniformTemplate::getCode)
                .containsExactly("STANDARD_A", "STANDARD_C");
    }
}
