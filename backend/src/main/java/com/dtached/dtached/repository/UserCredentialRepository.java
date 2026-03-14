package com.dtached.dtached.repository;

import com.dtached.dtached.model.UserCredential;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserCredentialRepository extends JpaRepository<UserCredential, Long> {
    List<UserCredential> findByUserId(Long userId);
    Optional<UserCredential> findByCredentialId(String credentialId);
    void deleteByIdAndUserId(Long id, Long userId);
    boolean existsByUserId(Long userId);
}
