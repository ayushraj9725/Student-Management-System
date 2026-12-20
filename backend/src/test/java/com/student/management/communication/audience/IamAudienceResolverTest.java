package com.student.management.communication.audience;

import com.student.management.communication.api.AudienceSpec;
import com.student.management.communication.api.AudienceTargetType;
import com.student.management.exception.BadRequestException;
import com.student.management.iam.api.AudienceDirectory;
import com.student.management.iam.api.AudienceMember;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class IamAudienceResolverTest {
    private final AudienceDirectory directory = mock(AudienceDirectory.class);
    private final IamAudienceResolver resolver = new IamAudienceResolver(directory);
    private final List<AudienceMember> members = List.of(
            new AudienceMember(5L, "Asha Rao", "asha@school.example"), new AudienceMember(9L, "Ravi", null));

    @Test
    void supportsOnlyIamBackedTargets() {
        for (var type : AudienceTargetType.values()) {
            boolean iam = type == AudienceTargetType.ALL_TENANT_USERS || type == AudienceTargetType.SCHOOL_GROUPS
                    || type == AudienceTargetType.ROLES || type == AudienceTargetType.INDIVIDUAL_USERS;
            assertEquals(iam, resolver.supports(type), type.name());
        }
    }

    @Test
    void routesEachTargetTypeToItsDirectoryQueryWithTheSchoolAndCursor() {
        when(directory.findAllActive(7L, 3L, 200)).thenReturn(members);
        when(directory.findActiveByGroupIds(7L, List.of(1L, 2L), 3L, 200)).thenReturn(members);
        when(directory.findActiveByRoleIds(7L, List.of(4L), 3L, 200)).thenReturn(members);
        when(directory.findActiveByUserIds(7L, List.of(5L), 3L, 200)).thenReturn(members);
        var specs = List.of(AudienceSpec.allTenantUsers(), AudienceSpec.schoolGroups(List.of(1L, 2L)),
                AudienceSpec.roles(List.of(4L)), AudienceSpec.singleUser(5L));
        for (var spec : specs) {
            var result = resolver.resolveChunk(7L, spec, 3L, AudienceResolver.CHUNK_SIZE);
            assertEquals(List.of(new AudienceRecipient(5L, "Asha Rao", "asha@school.example"),
                    new AudienceRecipient(9L, "Ravi", null)), result);
        }
        verify(directory).findAllActive(7L, 3L, 200);
        verify(directory).findActiveByGroupIds(7L, List.of(1L, 2L), 3L, 200);
        verify(directory).findActiveByRoleIds(7L, List.of(4L), 3L, 200);
        verify(directory).findActiveByUserIds(7L, List.of(5L), 3L, 200);
        verifyNoMoreInteractions(directory);
    }

    @Test
    void returnsEmptyChunkWhenNobodyMatches() {
        when(directory.findAllActive(7L, 0L, 200)).thenReturn(List.of());
        assertTrue(resolver.resolveChunk(7L, AudienceSpec.allTenantUsers(), 0L, 200).isEmpty());
    }

    @Test
    void refusesAudiencesThatBelongToFutureModules() {
        var students = new AudienceSpec(AudienceTargetType.ALL_STUDENTS, List.of());
        assertThrows(IllegalArgumentException.class, () -> resolver.resolveChunk(7L, students, 0L, 200));
        verifyNoInteractions(directory);
    }

    @Test
    void registryPicksTheMatchingResolverOrRejectsUnavailableTypes() {
        var registry = new AudienceResolverRegistry(List.of(resolver));
        assertSame(resolver, registry.forType(AudienceTargetType.ROLES));
        var error = assertThrows(BadRequestException.class, () -> registry.forType(AudienceTargetType.ALL_PARENTS));
        assertTrue(error.getMessage().contains("ALL_PARENTS"));
    }
}
