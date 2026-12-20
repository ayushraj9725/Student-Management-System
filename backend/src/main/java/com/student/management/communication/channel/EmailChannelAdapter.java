package com.student.management.communication.channel;

import com.student.management.communication.api.NotificationChannel;
import com.student.management.communication.dto.RenderedMessage;
import com.student.management.communication.service.TemplateRendererService;
import com.student.management.iam.api.EmailSendOutcome;
import com.student.management.iam.service.EmailNotificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Email channel. At most {@value #MAX_CONCURRENT_SENDS} sends run at once so a large broadcast
 * cannot starve the shared mail transport. The school name is added to the subject and body
 * through the templates; the sender address stays the platform address.
 */
@Slf4j
@Component
public class EmailChannelAdapter implements NotificationChannelAdapter {
    static final int MAX_CONCURRENT_SENDS = 10;
    private static final long PERMIT_WAIT_MILLIS = 30_000;
    private final String provider;

    private final EmailNotificationService emailService;
    private final TemplateRendererService renderer;
    private final Semaphore permits;
    private final long permitWaitMillis;

    /** The provider name (BREVO or SMTP) comes from the same {@code app.mail.provider} switch IAM uses. */
    @Autowired
    public EmailChannelAdapter(EmailNotificationService emailService, TemplateRendererService renderer,
                               @Value("${app.mail.provider:smtp}") String provider) {
        this(emailService, renderer, provider, MAX_CONCURRENT_SENDS, PERMIT_WAIT_MILLIS);
    }

    EmailChannelAdapter(EmailNotificationService emailService, TemplateRendererService renderer) {
        this(emailService, renderer, "smtp", MAX_CONCURRENT_SENDS, PERMIT_WAIT_MILLIS);
    }

    EmailChannelAdapter(EmailNotificationService emailService, TemplateRendererService renderer,
                        int maxConcurrentSends, long permitWaitMillis) {
        this(emailService, renderer, "smtp", maxConcurrentSends, permitWaitMillis);
    }

    private EmailChannelAdapter(EmailNotificationService emailService, TemplateRendererService renderer,
                                String provider, int maxConcurrentSends, long permitWaitMillis) {
        this.emailService = emailService;
        this.renderer = renderer;
        this.provider = provider == null || provider.isBlank() ? "SMTP" : provider.trim().toUpperCase(java.util.Locale.ROOT);
        this.permits = new Semaphore(maxConcurrentSends);
        this.permitWaitMillis = permitWaitMillis;
    }

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.EMAIL;
    }

    @Override
    public DeliveryResult send(DeliveryCommand command) {
        String address = command.recipient().email();
        if (!deliverable(address)) {
            log.debug("operation=email_channel outcome=skipped reason=no_valid_email organizationId={} userId={}",
                    command.organizationId(), command.recipient().userId());
            return DeliveryResult.skipped(provider, "NO_VALID_EMAIL");
        }
        RenderedMessage message = renderer.renderEmail(command.subjectTemplate(), command.bodyTemplate(), variables(command));
        if (message.subject().isBlank()) {
            return DeliveryResult.failed(provider, "EMPTY_SUBJECT");
        }
        if (!acquire()) {
            log.warn("operation=email_channel outcome=failed reason=rate_limited organizationId={}", command.organizationId());
            return DeliveryResult.failed(provider, "RATE_LIMITED");
        }
        try {
            EmailSendOutcome outcome = command.replyTo() == null
                    ? emailService.sendEmail(address.trim(), message.subject(), message.plainText(), message.html())
                    : emailService.sendEmail(address.trim(), message.subject(), message.plainText(), message.html(), command.replyTo());
            log.debug("operation=email_channel outcome={} organizationId={} userId={}",
                    outcome, command.organizationId(), command.recipient().userId());
            return switch (outcome) {
                case SENT -> DeliveryResult.sent(provider);
                case NOT_CONFIGURED -> DeliveryResult.skipped(provider, "PROVIDER_NOT_CONFIGURED");
                case FAILED -> DeliveryResult.failed(provider, "PROVIDER_ERROR");
            };
        } catch (RuntimeException ex) {
            log.error("operation=email_channel outcome=failed organizationId={} exception={}",
                    command.organizationId(), ex.getClass().getSimpleName());
            return DeliveryResult.failed(provider, "PROVIDER_ERROR");
        } finally {
            permits.release();
        }
    }

    private boolean acquire() {
        try {
            return permits.tryAcquire(permitWaitMillis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private Map<String, String> variables(DeliveryCommand command) {
        Map<String, String> values = new HashMap<>(command.variables());
        values.put("schoolName", command.schoolName());
        values.put("recipientName", command.recipient().fullName());
        return values;
    }

    private boolean deliverable(String address) {
        if (address == null) return false;
        String value = address.trim();
        int at = value.indexOf('@');
        return value.length() <= 150 && at > 0 && at == value.lastIndexOf('@') && at < value.length() - 1
                && value.chars().noneMatch(c -> c <= 0x20 || c == 0x7f || c == ',' || c == ';' || c == '<' || c == '>');
    }
}
