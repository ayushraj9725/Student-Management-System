package com.student.management.communication.audience;

import com.student.management.communication.api.AudienceSpec;
import com.student.management.communication.api.AudienceTargetType;

import java.util.List;

/**
 * Strategy that turns an {@link AudienceSpec} into verified recipients of one organization.
 * Callers page with a keyset cursor: pass the last returned user ID as {@code afterUserId}
 * (0 for the first chunk) and stop when fewer than {@code limit} recipients are returned.
 */
public interface AudienceResolver {
    int CHUNK_SIZE = 200;

    boolean supports(AudienceTargetType targetType);

    List<AudienceRecipient> resolveChunk(Long organizationId, AudienceSpec spec, Long afterUserId, int limit);
}
