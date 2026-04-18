package com.dtached.audit.infrastructure.repository;

import com.dtached.audit.domain.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    Page<AuditLog> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<AuditLog> findByEntityTypeIgnoreCaseOrderByCreatedAtDesc(String entityType, Pageable pageable);

    List<AuditLog> findByEntityTypeAndEntityIdOrderByCreatedAtDesc(String entityType, Long entityId);

    @Query("SELECT a FROM AuditLog a WHERE a.action = 'DELETE' ORDER BY a.createdAt DESC")
    Page<AuditLog> findDeleted(Pageable pageable);

    @Query("SELECT a FROM AuditLog a WHERE a.action = 'DELETE' AND a.entityType = :type ORDER BY a.createdAt DESC")
    Page<AuditLog> findDeletedByType(@Param("type") String entityType, Pageable pageable);
}
