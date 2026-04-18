package com.dtached.notification.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "email_log")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class EmailLog extends BaseEntity {

    @Column(name = "batch_id", nullable = false, length = 36)
    private String batchId;

    @Column(name = "email_type", nullable = false, length = 50)
    private String emailType;

    @Column(name = "recipient_email", nullable = false)
    private String recipientEmail;

    @Column(name = "recipient_name")
    private String recipientName;

    @Column(name = "recipient_user_id")
    private Long recipientUserId;

    @Column(nullable = false, length = 500)
    private String subject;

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String status = "SENT";

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "sent_by")
    private Long sentBy;

}
