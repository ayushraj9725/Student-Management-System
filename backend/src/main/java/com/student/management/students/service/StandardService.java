package com.student.management.students.service;

import com.student.management.platform.api.OrganizationCreated;
import com.student.management.students.api.ClassCatalog;
import com.student.management.students.dto.request.StandardRequest;
import com.student.management.students.dto.response.StandardResponse;

import java.util.List;

public interface StandardService extends ClassCatalog {
    /** List the tenant's classes and courses in display order. */
    List<StandardResponse> list(String slug);

    /** Add a uniquely named class or course. */
    StandardResponse create(String slug, StandardRequest request);

    /** Keep the current order and active flag when omitted. */
    StandardResponse update(String slug, Long id, StandardRequest request);

    /** Seed an empty school catalog in the onboarding transaction. */
    void provision(OrganizationCreated event);
}