package com.dtached.uniform.infrastructure.repository;

import com.dtached.uniform.domain.entity.UniformTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UniformTemplateRepository extends JpaRepository<UniformTemplate, Long> {
    List<UniformTemplate> findByActiveTrueOrderByDisplayOrderAsc();
    Optional<UniformTemplate> findByCode(String code);
}
