package com.student.management.applications.security;

import com.student.management.applications.service.ApplicationEntitlementService;
import com.student.management.exception.ForbiddenException;
import com.student.management.shared.context.TenantContext;
import com.student.management.shared.context.TenantContextHolder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.List;

/**
 * Enforces @RequiresApplication("...") at the API gateway layer (Gate 2) so disabled
 * modules cannot be accessed even if a caller crafts direct HTTP requests.
 */
@Component
@RequiredArgsConstructor
public class ApplicationEntitlementInterceptor implements HandlerInterceptor {

    private final ApplicationEntitlementService entitlementService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        RequiresApplication annotation = handlerMethod.getMethodAnnotation(RequiresApplication.class);
        if (annotation == null) {
            annotation = handlerMethod.getBeanType().getAnnotation(RequiresApplication.class);
        }
        if (annotation == null) {
            return true;
        }

        TenantContext ctx = TenantContextHolder.getContext();
        if (ctx == null || ctx.isSuperAdmin()) {
            return true;
        }

        Long orgId = ctx.organizationId();
        Long userId = ctx.userId();
        if (orgId == null || userId == null) {
            throw new ForbiddenException("Tenant context required to access application module " + annotation.value());
        }

        List<String> authorizedCodes = entitlementService.getAuthorizedApplicationCodes(userId, orgId);
        if (!authorizedCodes.contains(annotation.value())) {
            throw new ForbiddenException("Application module '" + annotation.value() + "' is not enabled or authorized for your school.");
        }
        return true;
    }
}
