package com.student.management.students.service;

import com.student.management.communication.service.CallerContext;
import com.student.management.communication.service.CallerContext.Caller;
import com.student.management.exception.DuplicateResourceException;
import com.student.management.exception.ResourceNotFoundException;
import com.student.management.platform.enums.InstitutionType;
import com.student.management.platform.repository.OrganizationRepository;
import com.student.management.students.dto.StandardRequest;
import com.student.management.students.dto.StandardResponse;
import com.student.management.students.entity.StudentStandard;
import com.student.management.students.repository.StudentStandardRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/** The school's own list of classes or courses. Never deleted, only deactivated. */
@Slf4j
@Service
@RequiredArgsConstructor
public class StandardService {

    private static final List<String> SCHOOL_DEFAULTS = defaultSchoolClasses();

    private final StudentStandardRepository standards;
    private final OrganizationRepository organizations;

    /** A school or college with no classes yet gets the defaults for its type (colleges get none). */
    @Transactional
    public List<StandardResponse> list(String slug) {
        Caller caller = CallerContext.require(slug, false);
        seedDefaultsIfEmpty(caller);
        return standards.findAllByOrganizationIdOrderBySortOrderAscNameAsc(caller.organizationId())
                .stream().map(StandardResponse::of).toList();
    }

    @Transactional
    public StandardResponse create(String slug, StandardRequest request) {
        Caller caller = CallerContext.require(slug, true);
        String name = request.name().trim();
        if (standards.existsByOrganizationIdAndNameIgnoreCase(caller.organizationId(), name)) {
            log.warn("operation=standard_create outcome=rejected reason=duplicate_name organizationId={} userId={}",
                    caller.organizationId(), caller.userId());
            throw new DuplicateResourceException("A class or course with this name already exists.");
        }
        StudentStandard standard = new StudentStandard();
        standard.setOrganizationId(caller.organizationId());
        standard.setName(name);
        standard.setSortOrder(request.sortOrder() != null ? request.sortOrder()
                : (int) standards.countByOrganizationId(caller.organizationId()) + 1);
        standard.setActive(request.active() == null || request.active());
        StudentStandard saved = standards.save(standard);
        log.info("operation=standard_create outcome=success organizationId={} userId={} standardId={}",
                caller.organizationId(), caller.userId(), saved.getId());
        return StandardResponse.of(saved);
    }

    @Transactional
    public StandardResponse update(String slug, Long id, StandardRequest request) {
        Caller caller = CallerContext.require(slug, true);
        StudentStandard standard = standards.findByIdAndOrganizationId(id, caller.organizationId())
                .orElseThrow(() -> new ResourceNotFoundException("Class or course not found."));
        String name = request.name().trim();
        if (standards.existsByOrganizationIdAndNameIgnoreCaseAndIdNot(caller.organizationId(), name, id)) {
            log.warn("operation=standard_update outcome=rejected reason=duplicate_name organizationId={} userId={} standardId={}",
                    caller.organizationId(), caller.userId(), id);
            throw new DuplicateResourceException("A class or course with this name already exists.");
        }
        standard.setName(name);
        if (request.sortOrder() != null) {
            standard.setSortOrder(request.sortOrder());
        }
        if (request.active() != null) {
            standard.setActive(request.active());
        }
        StudentStandard saved = standards.save(standard);
        log.info("operation=standard_update outcome=success organizationId={} userId={} standardId={} active={}",
                caller.organizationId(), caller.userId(), id, saved.isActive());
        return StandardResponse.of(saved);
    }

    private void seedDefaultsIfEmpty(Caller caller) {
        if (standards.countByOrganizationId(caller.organizationId()) > 0) {
            return;
        }
        InstitutionType type = organizations.findById(caller.organizationId())
                .map(o -> o.getInstitutionType()).orElse(InstitutionType.SCHOOL);
        if (type != InstitutionType.SCHOOL) {
            return;
        }
        int order = 1;
        for (String name : SCHOOL_DEFAULTS) {
            StudentStandard standard = new StudentStandard();
            standard.setOrganizationId(caller.organizationId());
            standard.setName(name);
            standard.setSortOrder(order++);
            standards.save(standard);
        }
        log.info("operation=standard_seed outcome=success organizationId={} count={}",
                caller.organizationId(), SCHOOL_DEFAULTS.size());
    }

    private static List<String> defaultSchoolClasses() {
        List<String> names = new ArrayList<>(List.of("Nursery", "LKG", "UKG"));
        for (int i = 1; i <= 12; i++) {
            names.add("Class " + i);
        }
        return List.copyOf(names);
    }
}
