package com.student.management.communication.service;

import com.student.management.exception.BadRequestException;
import com.student.management.exception.ForbiddenException;
import com.student.management.exception.ResourceNotFoundException;
import com.student.management.shared.context.TenantContext;
import com.student.management.shared.context.TenantContextHolder;
import com.student.management.shared.exception.TenantSuspendedException;
import org.springframework.data.domain.PageRequest;

/**
 * Who is calling and for which school, taken only from the verified tenant context (never from request data).
 */
public final class CallerContext {
    public static final int MAX_PAGE_SIZE = 100;

    public record Caller(Long organizationId, Long userId) {}

    private CallerContext() {}

    /** Active member of the school named in the URL. Writes are refused while the school or member is suspended. */
    public static Caller require(String slug, boolean write) {
        TenantContext context = TenantContextHolder.getContext();
        if (context == null || !context.hasTenant() || !context.activeMembership()
                || context.userId() == null || context.membershipId() == null) {
            throw new ForbiddenException("Active tenant membership is required.");
        }
        if (!context.organizationSlug().equals(slug)) {
            throw new ResourceNotFoundException("School not found.");
        }
        if (write && TenantContextHolder.isSuspended()) {
            throw new TenantSuspendedException("Write and edit operations are disabled in read-only mode.");
        }
        return new Caller(context.organizationId(), context.userId());
    }

    public static PageRequest page(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE || (long) page * size > Integer.MAX_VALUE) {
            throw new BadRequestException("Invalid page or size. Size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
        return PageRequest.of(page, size);
    }
}
