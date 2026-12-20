package com.student.management.communication.dto.request;

import jakarta.validation.constraints.NotNull;

/**
 * In-app delivery is the platform baseline and cannot be switched off; only the email choice is configurable.
 */
public record UpdateEventChannelRuleRequest(@NotNull Boolean inAppEnabled, @NotNull Boolean emailEnabled) {}
