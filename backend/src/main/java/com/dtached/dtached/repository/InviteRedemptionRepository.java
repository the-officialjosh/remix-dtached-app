package com.dtached.dtached.repository;

import com.dtached.dtached.model.InviteRedemption;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InviteRedemptionRepository extends JpaRepository<InviteRedemption, Long> {
    List<InviteRedemption> findByInviteId(Long inviteCodeId);
    List<InviteRedemption> findByRedeemedById(Long userId);
    List<InviteRedemption> findByStatus(String status);
}
