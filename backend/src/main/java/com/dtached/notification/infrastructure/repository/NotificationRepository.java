package com.dtached.notification.infrastructure.repository;

import com.dtached.notification.domain.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<Notification> findByUserIdAndIsReadFalseOrderByCreatedAtDesc(Long userId);
    long countByUserIdAndIsReadFalse(Long userId);

    /**
     * Soft-delete a single notification owned by the given user.
     *
     * <p>Marks the row {@code deleted_at = :now} so that subsequent reads are
     * transparently filtered by the entity's {@code @SQLRestriction("deleted_at
     * IS NULL")}. The row is preserved in the database for audit purposes
     * (#237). Returns the number of rows updated so callers can verify the
     * notification belonged to the user.
     */
    @Modifying
    @Query("UPDATE Notification n SET n.deletedAt = :now " +
           "WHERE n.user.id = :userId AND n.id = :id AND n.deletedAt IS NULL")
    int softDeleteByUserIdAndId(@Param("userId") Long userId,
                                @Param("id") Long id,
                                @Param("now") LocalDateTime now);

    /**
     * Soft-delete every notification owned by the given user.
     *
     * <p>Bulk-marks {@code deleted_at = :now} so all of a user's notifications
     * disappear from default reads while remaining queryable via native SQL for
     * audit (#237). Returns the number of rows updated.
     */
    @Modifying
    @Query("UPDATE Notification n SET n.deletedAt = :now " +
           "WHERE n.user.id = :userId AND n.deletedAt IS NULL")
    int softDeleteByUserId(@Param("userId") Long userId,
                           @Param("now") LocalDateTime now);
}
