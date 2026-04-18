package com.dtached.notification.infrastructure.repository;

import com.dtached.notification.domain.entity.EmailLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EmailLogRepository extends JpaRepository<EmailLog, Long> {

    Page<EmailLog> findAllByOrderByCreatedAtDesc(Pageable pageable);

    List<EmailLog> findByBatchId(String batchId);

    long countByBatchIdAndStatus(String batchId, String status);
}
