package com.student.management.students.service.impl;

import com.student.management.shared.context.CallerContext;
import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.exception.DuplicateResourceException;
import com.student.management.exception.ResourceNotFoundException;
import com.student.management.platform.api.OrganizationCreated;
import com.student.management.students.dto.request.StandardRequest;
import com.student.management.students.dto.response.StandardResponse;
import com.student.management.students.entity.StudentStandard;
import com.student.management.students.mapper.StudentMapper;
import com.student.management.students.repository.StudentStandardRepository;
import com.student.management.students.service.StandardService;
import com.student.management.students.util.StudentWriteLog;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** The school's own list of classes or courses. Never deleted, only deactivated. */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StandardServiceImpl implements StandardService {

    private static final List<String> SCHOOL_DEFAULTS = defaultSchoolClasses();

    private final StudentStandardRepository standards;
    private final StudentMapper mapper;

    /** Reading settings never provisions classes, including for suspended tenants. */
    @Override
    public List<StandardResponse> list(String slug) {
        Caller caller = CallerContext.require(slug, false);
        log.debug("operation=standard_list organizationId={} userId={}", caller.organizationId(), caller.userId());
        return standards.findAllByOrganizationIdOrderBySortOrderAscNameAsc(caller.organizationId())
                .stream().map(mapper::standard).toList();
    }

    @Override
    public Optional<String> activeName(Long organizationId, Long standardId) {
        return standards.findByIdAndOrganizationId(standardId, organizationId)
                .filter(StudentStandard::isActive).map(StudentStandard::getName);
    }

    @Override
    public Map<Long, String> names(Long organizationId, Collection<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return standards.findAllByOrganizationIdAndIdIn(organizationId, Set.copyOf(ids)).stream()
                .collect(Collectors.toMap(StudentStandard::getId, StudentStandard::getName));
    }

    @Override
    public boolean afterFirstLevel(Long organizationId, Long standardId) {
        return standards.firstActiveId(organizationId).map(first -> !first.equals(standardId)).orElse(false);
    }

    /** A tenant manager can add a class or course without changing another school's catalog. */
    @Override
    @Transactional
    public StandardResponse create(String slug, StandardRequest request) {
        Caller caller = CallerContext.require(slug, true);
        String name = request.name().trim();
        if (standards.existsByOrganizationIdAndNameIgnoreCase(caller.organizationId(), name)) {
            log.warn("operation=standard_create outcome=rejected reason=duplicate_name organizationId={} userId={}",
                    caller.organizationId(), caller.userId());
            throw new DuplicateResourceException("A class or course with this name already exists.");
        }
        int order = request.sortOrder() != null ? request.sortOrder()
                : (int) standards.countByOrganizationId(caller.organizationId()) + 1;
        boolean active = !Boolean.FALSE.equals(request.active());
        StudentStandard saved = standards.save(mapper.newStandard(caller.organizationId(), name, active, order));
        StudentWriteLog.afterCommit(() -> log.info("operation=standard_create outcome=success organizationId={} userId={} standardId={}",
                caller.organizationId(), caller.userId(), saved.getId()));
        return mapper.standard(saved);
    }

    /** Deactivation prevents new assignments but keeps existing references valid. */
    @Override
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
        mapper.updateStandard(standard, name, request);
        StudentStandard saved = standards.save(standard);
        StudentWriteLog.afterCommit(() -> log.info("operation=standard_update outcome=success organizationId={} userId={} standardId={} active={}",
                caller.organizationId(), caller.userId(), id, saved.isActive()));
        return mapper.standard(saved);
    }

    /** Runs synchronously inside onboarding; no other request can see a half-created school. */
    @Override
    @EventListener
    @Transactional
    public void provision(OrganizationCreated event) {
        if (!event.isSchool() || standards.countByOrganizationId(event.organizationId()) > 0) {
            return;
        }
        int order = 1;
        for (String name : SCHOOL_DEFAULTS) {
            standards.save(mapper.newStandard(event.organizationId(), name, true, order++));
        }
        StudentWriteLog.afterCommit(() -> log.info("operation=standard_seed outcome=success organizationId={} count={}",
                event.organizationId(), SCHOOL_DEFAULTS.size()));
    }

    private static List<String> defaultSchoolClasses() {
        List<String> names = new ArrayList<>(List.of("Nursery", "LKG", "UKG"));
        for (int i = 1; i <= 12; i++) {
            names.add("Class " + i);
        }
        return List.copyOf(names);
    }
}
