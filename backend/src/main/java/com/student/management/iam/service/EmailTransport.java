package com.student.management.iam.service;

/**
 * Pluggable transport abstraction for outbound email delivery (SMTP, Brevo HTTPS API, etc.).
 * Allows switching or removing email providers via configuration without modifying callers.
 */
public interface EmailTransport {

    /**
     * Dispatches a single email through the configured provider.
     *
     * @param toEmail     Recipient email address
     * @param subject     Email subject
     * @param plainText   Plain-text body
     * @param htmlContent HTML body
     * @return true if the provider accepted the message for delivery, false if unconfigured
     * @throws Exception when transport delivery fails
     */
    boolean send(String toEmail, String subject, String plainText, String htmlContent) throws Exception;

    /**
     * Same as {@link #send} but replies go to {@code replyTo} (a school's own address).
     * A null or blank {@code replyTo} means the platform default. Transports that cannot set it ignore it.
     */
    default boolean send(String toEmail, String subject, String plainText, String htmlContent, String replyTo) throws Exception {
        return send(toEmail, subject, plainText, htmlContent);
    }
}
