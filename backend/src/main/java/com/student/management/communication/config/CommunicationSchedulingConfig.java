package com.student.management.communication.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables scheduled work only while the outbox engine is on ({@code communication.outbox.enabled}, default true).
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "communication.outbox.enabled", havingValue = "true", matchIfMissing = true)
public class CommunicationSchedulingConfig {
}
