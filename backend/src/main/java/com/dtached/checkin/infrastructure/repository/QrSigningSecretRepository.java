package com.dtached.checkin.infrastructure.repository;

import com.dtached.checkin.domain.entity.QrSigningSecret;
import com.dtached.checkin.domain.entity.QrSigningSecretStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface QrSigningSecretRepository extends JpaRepository<QrSigningSecret, Long> {

    /** At most one row is ACTIVE at a time (enforced by the partial unique index). */
    Optional<QrSigningSecret> findByStatus(QrSigningSecretStatus status);

    Optional<QrSigningSecret> findByLabel(String label);

    List<QrSigningSecret> findAllByStatusIn(Collection<QrSigningSecretStatus> statuses);
}
