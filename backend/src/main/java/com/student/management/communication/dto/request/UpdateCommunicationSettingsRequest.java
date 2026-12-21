package com.student.management.communication.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateCommunicationSettingsRequest(
        @NotBlank @Size(max = 150) String senderDisplayName,
        @Email @Size(max = 150) String replyToEmail,
        @NotNull Boolean emailSyncEnabled
) {}
