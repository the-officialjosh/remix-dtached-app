package com.dtached.uniform.infrastructure.repository;

import com.dtached.uniform.domain.entity.UniformRequestFile;
import com.dtached.uniform.domain.enums.UniformFileKind;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UniformRequestFileRepository extends JpaRepository<UniformRequestFile, Long> {
    List<UniformRequestFile> findByUniformRequestId(Long requestId);
    List<UniformRequestFile> findByUniformRequestIdAndKind(Long requestId, UniformFileKind kind);
}
