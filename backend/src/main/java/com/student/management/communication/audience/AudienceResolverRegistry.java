package com.student.management.communication.audience;

import com.student.management.communication.api.AudienceTargetType;
import com.student.management.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Selects the resolver for an audience type. New modules add a resolver bean; nothing else changes.
 */
@Component
@RequiredArgsConstructor
public class AudienceResolverRegistry {
    private final List<AudienceResolver> resolvers;

    public List<AudienceTargetType> supportedTypes() {
        return java.util.Arrays.stream(AudienceTargetType.values())
                .filter(type -> resolvers.stream().anyMatch(resolver -> resolver.supports(type))).toList();
    }

    public AudienceResolver forType(AudienceTargetType targetType) {
        return resolvers.stream()
                .filter(resolver -> resolver.supports(targetType))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Audience type is not available yet: " + targetType));
    }
}
