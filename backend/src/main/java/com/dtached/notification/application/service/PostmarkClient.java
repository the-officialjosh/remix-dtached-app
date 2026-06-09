package com.dtached.notification.application.service;

import com.postmarkapp.postmark.Postmark;
import com.postmarkapp.postmark.client.ApiClient;
import com.postmarkapp.postmark.client.data.model.message.Message;
import com.postmarkapp.postmark.client.data.model.message.MessageResponse;
import com.dtached.notification.port.EmailAttachment;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Thin wrapper around the Postmark SDK that accepts an already-rendered
 * subject + HTML body and dispatches through the configured message stream.
 *
 * <p>No template loading, no business rules — that's
 * {@link EmailTemplateRenderer} and the {@code *EmailService} classes above
 * this one. When mail is disabled or no token is configured, the client
 * logs the would-be message and returns {@code true} so downstream flows
 * continue without noise in dev/test.
 */
@Service
@Slf4j
public class PostmarkClient {

    /** Transactional (one-to-one) Postmark stream. */
    public static final String STREAM_OUTBOUND = "outbound";

    /** Broadcast (one-to-many) Postmark stream. */
    public static final String STREAM_BROADCAST = "broadcast";

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    @Value("${app.mail.from:noreply@dtached.com}")
    private String fromAddress;

    @Value("${app.mail.from-name:Dtached Platform}")
    private String fromName;

    @Value("${app.postmark.server-token:}")
    private String postmarkToken;

    /** Send via the default {@link #STREAM_OUTBOUND} (transactional) stream. */
    public boolean send(String to, String subject, String htmlBody) {
        return send(to, subject, htmlBody, STREAM_OUTBOUND);
    }

    /** Send via the {@link #STREAM_BROADCAST} stream for bulk delivery. */
    public boolean sendBroadcast(String to, String subject, String htmlBody) {
        return send(to, subject, htmlBody, STREAM_BROADCAST);
    }

    /**
     * Core send method with configurable message stream.
     * Falls back to logging if mail is disabled or token is missing.
     */
    public boolean send(String to, String subject, String htmlBody, String stream) {
        if (!mailEnabled || postmarkToken == null || postmarkToken.isBlank()) {
            log.info("📧 EMAIL (not sent — mail disabled):\n  To: {}\n  Subject: {}\n  Stream: {}", to, subject, stream);
            return true;
        }

        try {
            ApiClient client = Postmark.getApiClient(postmarkToken);
            Message message = new Message(
                    fromName + " <" + fromAddress + ">",
                    to,
                    subject,
                    htmlBody
            );
            message.setMessageStream(stream);
            MessageResponse response = client.deliverMessage(message);
            log.info("📧 EMAIL SENT [{}]: To={} Subject={} MessageId={}", stream, to, subject, response.getMessageId());
            return true;
        } catch (Exception e) {
            log.error("📧 EMAIL FAILED [{}]: To={} Subject={} Error={}", stream, to, subject, e.getMessage());
            return false;
        }
    }

    /** True when outbound mail is actually enabled and a Postmark token is configured. */
    public boolean isMailEnabled() {
        return mailEnabled && postmarkToken != null && !postmarkToken.isBlank();
    }

    /**
     * Send an HTML email with file attachments via the outbound stream. Unlike
     * {@link #send}, returns {@code false} when mail is disabled — the admin-facing
     * caller (contact-sheet export) reports the real outcome rather than a silent no-op.
     */
    public boolean sendWithAttachments(String to, String subject, String htmlBody,
                                       List<EmailAttachment> attachments) {
        if (!isMailEnabled()) {
            log.info("📧 EMAIL w/attachments (not sent — mail disabled):\n  To: {}\n  Subject: {}", to, subject);
            return false;
        }
        try {
            ApiClient client = Postmark.getApiClient(postmarkToken);
            Message message = new Message(
                    fromName + " <" + fromAddress + ">",
                    to,
                    subject,
                    htmlBody
            );
            message.setMessageStream(STREAM_OUTBOUND);
            if (attachments != null) {
                for (EmailAttachment a : attachments) {
                    message.addAttachment(a.filename(), a.content(), a.contentType());
                }
            }
            MessageResponse response = client.deliverMessage(message);
            log.info("📧 EMAIL SENT [outbound, {} attachment(s)]: To={} Subject={} MessageId={}",
                    attachments == null ? 0 : attachments.size(), to, subject, response.getMessageId());
            return true;
        } catch (Exception e) {
            log.error("📧 EMAIL w/attachments FAILED: To={} Subject={} Error={}", to, subject, e.getMessage());
            return false;
        }
    }
}
