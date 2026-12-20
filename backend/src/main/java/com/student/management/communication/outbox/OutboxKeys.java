package com.student.management.communication.outbox;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Builds the per-school unique job keys. Caller-supplied keys (up to 150 characters) are hashed so the
 * prefixed key always fits the 150-character column while staying deterministic.
 */
public final class OutboxKeys {
    private OutboxKeys() {}

    public static String event(String callerKey) {
        return "event:" + sha256(callerKey);
    }

    public static String announcement(String callerKey) {
        return "announcement:" + sha256(callerKey);
    }

    public static String external(Long fanoutJobId, Long firstUserIdOfChunk) {
        return "external:" + fanoutJobId + ":" + firstUserIdOfChunk;
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
