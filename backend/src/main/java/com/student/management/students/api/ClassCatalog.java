package com.student.management.students.api;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/** Tenant's class/course references, independent of yearly enrolment, sections and teachers. */
public interface ClassCatalog {
    Optional<String> activeName(Long organizationId, Long standardId);

    /** Include inactive classes for historical records, with one lookup per page. */
    Map<Long, String> names(Long organizationId, Collection<Long> ids);

    boolean afterFirstLevel(Long organizationId, Long standardId);
}
