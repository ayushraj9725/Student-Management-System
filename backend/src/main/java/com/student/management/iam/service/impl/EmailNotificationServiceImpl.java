package com.student.management.iam.service.impl;

import com.student.management.iam.api.EmailSendOutcome;
import com.student.management.iam.service.EmailNotificationService;
import com.student.management.iam.service.EmailTransport;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

/**
 * Enterprise asynchronous implementation of email notifications.
 * Delegates actual delivery to the configured EmailTransport (SMTP or Brevo HTTPS),
 * decoupling network I/O and provider choices from database transactions and callers.
 */
@Slf4j
@Service
public class EmailNotificationServiceImpl implements EmailNotificationService {

    @Autowired(required = false)
    private EmailTransport emailTransport;

    @Value("${app.mail.sender-email:${spring.mail.username:ayushrajtech01@gmail.com}}")
    private String mailUsername;

    @Value("${app.mail.from-name:My School Care}")
    private String mailFromName;

    @Value("${app.mail.reply-to:noreply@myschoolcare.com}")
    private String mailReplyTo;

    @Async("tenantTaskExecutor")
    @Override
    public CompletableFuture<Boolean> sendEmailAsync(String toEmail, String subject, String plainText, String htmlContent) {
        log.info("Initiating asynchronous email dispatch to: {} with subject: '{}'", toEmail, subject);

        if (emailTransport != null) {
            try {
                if (emailTransport.send(toEmail, subject, plainText, htmlContent)) {
                    return CompletableFuture.completedFuture(true);
                }
            } catch (Exception ex) {
                log.warn("Asynchronous email dispatch failed via {}: {}. Falling back to dev simulation.",
                        emailTransport.getClass().getSimpleName(), ex.getMessage());
            }
        }

        // Local development / testing simulation fallback
        log.info("==================================================");
        log.info("[MY SCHOOL CARE ASYNC DEV EMAIL / OTP DISPATCH]");
        log.info("TO: {}", toEmail);
        log.info("SUBJECT: {}", subject);
        log.info("FROM: {} <{}>", mailFromName, mailUsername);
        log.info("REPLY-TO: {}", mailReplyTo);
        log.info("==================================================");

        return CompletableFuture.completedFuture(true);
    }

    @Override
    public EmailSendOutcome sendEmail(String toEmail, String subject, String plainText, String htmlContent) {
        return sendEmail(toEmail, subject, plainText, htmlContent, null);
    }

    @Override
    public EmailSendOutcome sendEmail(String toEmail, String subject, String plainText, String htmlContent, String replyTo) {
        if (emailTransport == null) {
            log.warn("operation=email_send outcome=not_configured reason=no_transport");
            return EmailSendOutcome.NOT_CONFIGURED;
        }
        try {
            if (emailTransport.send(toEmail, subject, plainText, htmlContent, replyTo)) {
                return EmailSendOutcome.SENT;
            }
            log.warn("operation=email_send outcome=not_configured transport={}", emailTransport.getClass().getSimpleName());
            return EmailSendOutcome.NOT_CONFIGURED;
        } catch (Exception ex) {
            log.warn("operation=email_send outcome=failed transport={} exception={}",
                    emailTransport.getClass().getSimpleName(), ex.getClass().getSimpleName());
            return EmailSendOutcome.FAILED;
        }
    }
}
