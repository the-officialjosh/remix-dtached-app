package com.dtached.auth.infrastructure.repository;

import com.dtached.auth.domain.entity.UserCredential;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserCredentialRepository extends JpaRepository<UserCredential, Long> {
    List<UserCredential> findByUserId(Long userId);
    Optional<UserCredential> findByCredentialId(String credentialId);
    void deleteByIdAndUserId(Long id, Long userId);
    boolean existsByUserId(Long userId);
}
