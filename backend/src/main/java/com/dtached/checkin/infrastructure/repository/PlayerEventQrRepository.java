package com.dtached.checkin.infrastructure.repository;

import com.dtached.checkin.domain.entity.PlayerEventQr;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PlayerEventQrRepository extends JpaRepository<PlayerEventQr, Long> {

    Optional<PlayerEventQr> findByPlayerEventRegistrationId(Long registrationId);

    /** Find a QR row only if it has not been revoked — used by the verify path. */
    Optional<PlayerEventQr> findByIdAndRevokedAtIsNull(Long id);
}
