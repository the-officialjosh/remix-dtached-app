package com.dtached.notification.port;

/**
 * Flat value type for a file attached to an outbound email (e.g. a CSV
 * export). Lives on the notification port surface so cross-domain callers
 * can pass attachments through {@link EmailPort#sendWithAttachments}
 * without importing the Postmark client or any notification-internal type.
 *
 * @param filename    display name shown in the recipient's mail client
 * @param contentType MIME type, e.g. {@code "text/csv"}
 * @param content     raw bytes of the attachment
 */
public record EmailAttachment(String filename, String contentType, byte[] content) {
}
