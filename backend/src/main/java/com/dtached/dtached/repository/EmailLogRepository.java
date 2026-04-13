package com.dtached.dtached.repository;

import com.dtached.dtached.model.EmailLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EmailLogRepository extends JpaRepository<EmailLog, Long> {

    List<EmailLog> findAllByOrderByCreatedAtDesc();

    List<EmailLog> findByBatchId(String batchId);

    long countByBatchIdAndStatus(String batchId, String status);
}
