package com.student.management.communication.dto.response;

public record CommunicationSettingsResponse(String senderDisplayName, String replyToEmail, boolean emailSyncEnabled,
                                            boolean whatsappSyncEnabled, boolean smsSyncEnabled) {}
