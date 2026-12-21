package com.student.management.communication.service;

import com.student.management.communication.entity.CommunicationSettings;
import com.student.management.communication.entity.EventChannelRule;
import com.student.management.communication.repository.CommunicationSettingsRepository;
import com.student.management.communication.repository.EventChannelRuleRepository;
import com.student.management.platform.api.OrganizationDirectory;
import com.student.management.platform.api.OrganizationProfile;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ExternalDeliveryPolicyTest {
    private static final String EVENT = "IAM_ROLE_ASSIGNED";
    private final OrganizationDirectory organizations = mock(OrganizationDirectory.class);
    private final CommunicationSettingsRepository settings = mock(CommunicationSettingsRepository.class);
    private final EventChannelRuleRepository rules = mock(EventChannelRuleRepository.class);
    private final ExternalDeliveryPolicy policy = new ExternalDeliveryPolicy(organizations, settings, rules);

    private void school(boolean suspended, boolean communication) {
        when(organizations.findProfile(7L)).thenReturn(Optional.of(
                new OrganizationProfile(7L, "School", "school", suspended, communication)));
    }

    private void syncOn(boolean on) {
        when(settings.findSettings(7L)).thenReturn(Optional.of(CommunicationSettings.builder()
                .organizationId(7L).senderDisplayName("DPS").emailSyncEnabled(on).build()));
    }

    private void rule(boolean email) {
        when(rules.findEventRule(7L, EVENT)).thenReturn(Optional.of(
                EventChannelRule.builder().organizationId(7L).eventCode(EVENT).emailEnabled(email).build()));
    }

    @Test
    void emailIsAllowedOnlyWhenEveryConditionHolds() {
        school(false, true);
        syncOn(true);
        rule(true);
        assertTrue(policy.emailAllowed(7L, EVENT, true));
        assertFalse(policy.emailAllowed(7L, EVENT, false), "sender did not ask for email");
    }

    @Test
    void eachMissingConditionBlocksEmail() {
        school(false, false);
        syncOn(true);
        rule(true);
        assertFalse(policy.emailAllowed(7L, EVENT, true), "COMMUNICATION not enabled for the school");
        school(true, true);
        assertFalse(policy.emailAllowed(7L, EVENT, true), "suspended school");
        school(false, true);
        syncOn(false);
        assertFalse(policy.emailAllowed(7L, EVENT, true), "email sync switched off");
        syncOn(true);
        rule(false);
        assertFalse(policy.emailAllowed(7L, EVENT, true), "event rule says in-app only");
        when(organizations.findProfile(7L)).thenReturn(Optional.empty());
        assertFalse(policy.emailAllowed(7L, EVENT, true), "unknown school");
    }

    @Test
    void defaultsApplyWhenTheSchoolHasNotConfiguredAnything() {
        school(false, true);
        when(settings.findSettings(7L)).thenReturn(Optional.empty());
        when(rules.findEventRule(7L, EVENT)).thenReturn(Optional.empty());
        when(rules.findEventRule(7L, "STUDENT_STATUS_UPDATED")).thenReturn(Optional.empty());
        assertTrue(policy.emailAllowed(7L, EVENT, true), "IAM_ROLE_ASSIGNED sends email by default");
        assertFalse(policy.emailAllowed(7L, "STUDENT_STATUS_UPDATED", true), "in-app only by default");
    }

    @Test
    void announcementsHaveNoEventRule() {
        school(false, true);
        syncOn(true);
        assertTrue(policy.emailAllowed(7L, null, true));
        verifyNoInteractions(rules);
    }
}
