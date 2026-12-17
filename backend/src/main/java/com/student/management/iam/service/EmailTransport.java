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
}
