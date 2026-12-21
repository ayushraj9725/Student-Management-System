package com.student.management.iam.service.impl;

import com.student.management.iam.service.EmailTransport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

/**
 * Standard SMTP email transport backed by Spring JavaMailSender.
 * Active by default for local development and AWS SES/SMTP production environments.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.mail.provider", havingValue = "smtp", matchIfMissing = true)
public class SmtpEmailTransport implements EmailTransport {

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${app.mail.sender-email:${spring.mail.username:ayushrajtech01@gmail.com}}")
    private String senderEmail;

    @Value("${app.mail.from-name:My School Care}")
    private String mailFromName;

    @Value("${app.mail.reply-to:noreply@myschoolcare.com}")
    private String mailReplyTo;

    @Override
    public boolean send(String toEmail, String subject, String plainText, String htmlContent) throws Exception {
        return send(toEmail, subject, plainText, htmlContent, null);
    }

    @Override
    public boolean send(String toEmail, String subject, String plainText, String htmlContent, String replyTo) throws Exception {
        if (mailSender == null) {
            return false;
        }

        MimeMessage mimeMessage = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");

        helper.setTo(toEmail);
        helper.setSubject(subject);
        helper.setFrom(new InternetAddress(senderEmail, mailFromName));
        boolean custom = replyTo != null && !replyTo.isBlank();
        helper.setReplyTo(custom ? new InternetAddress(replyTo.trim())
                : new InternetAddress(mailReplyTo, mailFromName + " No-Reply"));
        helper.setText(plainText, htmlContent);

        mailSender.send(mimeMessage);
        log.info("operation=smtp_send outcome=sent customReplyTo={}", custom);
        return true;
    }
}
