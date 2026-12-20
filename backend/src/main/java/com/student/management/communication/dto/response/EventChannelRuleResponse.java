package com.student.management.communication.dto.response;

public record EventChannelRuleResponse(String eventCode, String moduleCode, String description, boolean inAppEnabled,
                                       boolean emailEnabled, boolean whatsappEnabled, boolean smsEnabled) {}
