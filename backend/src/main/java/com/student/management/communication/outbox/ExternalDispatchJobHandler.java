package com.student.management.communication.outbox;

import com.student.management.communication.api.NotificationChannel;
import com.student.management.communication.audience.AudienceRecipient;
import com.student.management.communication.channel.DeliveryCommand;
import com.student.management.communication.channel.DeliveryResult;
import com.student.management.communication.channel.NotificationChannelAdapter;
import com.student.management.communication.entity.DeliveryLog;
import com.student.management.communication.entity.OutboxJob;
import com.student.management.communication.outbox.payload.ExternalPayload;
import com.student.management.communication.repository.CommunicationSettingsRepository;
import com.student.management.communication.repository.DeliveryLogRepository;
import com.student.management.communication.service.EffectiveTemplateService;
import com.student.management.communication.service.ExternalDeliveryPolicy;
import com.student.management.iam.api.AudienceDirectory;
import com.student.management.iam.api.AudienceMember;
import com.student.management.platform.api.OrganizationDirectory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Sends one chunk of queued emails. No database connection is held while talking to the mail provider:
 * read (short tx) -> send (no tx) -> write results (short tx). Only failed rows are retried.
 */
@Slf4j
@Component
public class ExternalDispatchJobHandler implements OutboxJobHandler {
    static final Duration TIME_BUDGET = Duration.ofMinutes(3);

    private record Target(Long logId, Long userId) {}

    private record Outcome(Long logId, String address, DeliveryResult result) {}

    private final ObjectMapper mapper;
    private final DeliveryLogRepository logs;
    private final AudienceDirectory directory;
    private final NotificationChannelAdapter email;
    private final EffectiveTemplateService templates;
    private final ExternalDeliveryPolicy policy;
    private final CommunicationSettingsRepository settings;
    private final OrganizationDirectory organizations;
    private final TransactionTemplate tx;
    private final String frontendUrl;

    public ExternalDispatchJobHandler(ObjectMapper mapper, DeliveryLogRepository logs, AudienceDirectory directory,
                                      List<NotificationChannelAdapter> adapters, EffectiveTemplateService templates,
                                      ExternalDeliveryPolicy policy, CommunicationSettingsRepository settings,
                                      OrganizationDirectory organizations, PlatformTransactionManager manager,
                                      @Value("${app.mail.frontend-url:}") String frontendUrl) {
        this.mapper = mapper;
        this.logs = logs;
        this.directory = directory;
        this.email = adapters.stream().filter(a -> a.channel() == NotificationChannel.EMAIL).findFirst().orElseThrow();
        this.templates = templates;
        this.policy = policy;
        this.settings = settings;
        this.organizations = organizations;
        this.tx = new TransactionTemplate(manager);
        this.frontendUrl = frontendUrl == null ? "" : frontendUrl.replaceAll("/+$", "");
    }

    @Override
    public boolean handles(OutboxJob.Type type) {
        return type == OutboxJob.Type.DISPATCH_EXTERNAL;
    }

    @Override
    public void handle(ClaimedJob job) {
        Long orgId = job.organizationId();
        ExternalPayload p = mapper.readValue(job.payloadJson(), ExternalPayload.class);
        List<Target> targets = tx.execute(s -> logs.findByIds(orgId, p.logIds(),
                        List.of(DeliveryLog.Status.QUEUED, DeliveryLog.Status.FAILED)).stream()
                .map(l -> new Target(l.getId(), l.getRecipientUserId())).toList());
        if (targets == null || targets.isEmpty()) return;

        boolean allowed = policy.emailAllowed(orgId, p.eventCode(), true);
        Map<Long, AudienceMember> members = new HashMap<>();
        directory.findActiveByUserIds(orgId, targets.stream().map(Target::userId).distinct().toList(), 0L, 200)
                .forEach(m -> members.put(m.userId(), m));
        var template = templates.resolve(orgId, p.templateKey(), NotificationChannel.EMAIL);
        var schoolSettings = settings.findSettings(orgId);
        String schoolName = schoolSettings.map(s -> s.getSenderDisplayName())
                .or(() -> organizations.findProfile(orgId).map(o -> o.name())).orElse("Your school");
        String replyTo = schoolSettings.map(s -> s.getReplyToEmail()).orElse(null);
        Map<String, String> vars = Map.of("title", p.title(), "message", p.message(),
                "actionUrl", absolute(p.actionUrl()));

        List<Outcome> outcomes = new java.util.ArrayList<>();
        long deadline = System.nanoTime() + TIME_BUDGET.toNanos();
        boolean outOfTime = false;
        for (Target target : targets) {
            if (System.nanoTime() > deadline) {
                outOfTime = true;
                break;
            }
            AudienceMember member = members.get(target.userId());
            DeliveryResult result;
            if (!allowed) {
                result = DeliveryResult.skipped(null, "EMAIL_DISABLED");
            } else if (member == null) {
                result = DeliveryResult.skipped(null, "RECIPIENT_INACTIVE");
            } else {
                result = email.send(new DeliveryCommand(orgId, schoolName,
                        new AudienceRecipient(member.userId(), member.fullName(), member.email()),
                        template.subject(), template.body(), vars, replyTo));
            }
            outcomes.add(new Outcome(target.logId(), member == null ? null : member.email(), result));
        }
        apply(orgId, outcomes);

        long retryable = outcomes.stream().filter(o -> o.result().retryable()).count();
        log.info("operation=external_dispatch jobId={} organizationId={} attempted={} sent={} retryable={} outOfTime={}",
                job.id(), orgId, outcomes.size(),
                outcomes.stream().filter(o -> o.result().status() == DeliveryLog.Status.SENT).count(),
                retryable, outOfTime);
        if (retryable > 0 || outOfTime) {
            throw new IllegalStateException(outOfTime ? "TIME_BUDGET_EXCEEDED" : "EMAIL_SEND_FAILED");
        }
    }

    private void apply(Long orgId, List<Outcome> outcomes) {
        Map<Long, Outcome> byId = new HashMap<>();
        outcomes.forEach(o -> byId.put(o.logId(), o));
        ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
        tx.executeWithoutResult(s -> logs.findByIds(orgId, byId.keySet(),
                List.of(DeliveryLog.Status.QUEUED, DeliveryLog.Status.FAILED)).forEach(l -> {
            Outcome o = byId.get(l.getId());
            l.setStatus(o.result().status());
            l.setProviderName(o.result().providerName());
            l.setErrorMessage(o.result().errorCode());
            l.setAttemptCount(l.getAttemptCount() + 1);
            if (o.address() != null && !o.address().isBlank() && o.address().length() <= 200) {
                l.setRecipientAddress(o.address().trim());
            }
            l.setSentAt(o.result().status() == DeliveryLog.Status.SENT ? now : null);
        }));
    }

    private String absolute(String actionUrl) {
        if (actionUrl == null || actionUrl.isBlank()) return "";
        return actionUrl.startsWith("/") && !frontendUrl.isBlank() ? frontendUrl + actionUrl : actionUrl;
    }
}
