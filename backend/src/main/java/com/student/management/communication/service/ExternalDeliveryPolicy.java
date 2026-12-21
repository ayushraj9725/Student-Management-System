package com.student.management.communication.service;

import com.student.management.communication.catalog.CommunicationEventCatalog;
import com.student.management.communication.entity.CommunicationSettings;
import com.student.management.communication.entity.EventChannelRule;
import com.student.management.communication.repository.CommunicationSettingsRepository;
import com.student.management.communication.repository.EventChannelRuleRepository;
import com.student.management.platform.api.OrganizationDirectory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Option 2 entitlement: in-app is always allowed; email only when the school has the COMMUNICATION
 * application, is not suspended, has email sync switched on, and (for system events) its rule allows it.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ExternalDeliveryPolicy {
    private final OrganizationDirectory organizations;
    private final CommunicationSettingsRepository settings;
    private final EventChannelRuleRepository rules;

    /**
     * @param eventCode system event code, or null for human announcements
     * @param requested whether the sender asked for email at all
     */
    public boolean emailAllowed(Long organizationId, String eventCode, boolean requested) {
        if (!requested) return false;
        var profile = organizations.findProfile(organizationId).orElse(null);
        if (profile == null || profile.suspended() || !profile.communicationEnabled()) {
            log.debug("operation=email_policy outcome=denied reason=entitlement organizationId={}", organizationId);
            return false;
        }
        boolean syncOn = settings.findSettings(organizationId).map(CommunicationSettings::isEmailSyncEnabled).orElse(true);
        if (!syncOn) {
            log.debug("operation=email_policy outcome=denied reason=email_sync_off organizationId={}", organizationId);
            return false;
        }
        if (eventCode == null) return true;
        boolean ruleAllows = rules.findEventRule(organizationId, eventCode)
                .map(EventChannelRule::isEmailEnabled)
                .orElseGet(() -> CommunicationEventCatalog.valueOf(eventCode).isEmailEnabledByDefault());
        if (!ruleAllows) {
            log.debug("operation=email_policy outcome=denied reason=event_rule organizationId={}", organizationId);
        }
        return ruleAllows;
    }
}
