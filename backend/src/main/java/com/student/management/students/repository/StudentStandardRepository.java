package com.student.management.students.repository;

import com.student.management.students.entity.StudentStandard;
import org.springframework.data.repository.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StudentStandardRepository extends Repository<StudentStandard, Long> {

    StudentStandard save(StudentStandard standard);

    Optional<StudentStandard> findByIdAndOrganizationId(Long id, Long organizationId);

    List<StudentStandard> findAllByOrganizationIdOrderBySortOrderAscNameAsc(Long organizationId);

    List<StudentStandard> findAllByOrganizationIdAndIdIn(Long organizationId, Collection<Long> ids);

    long countByOrganizationId(Long organizationId);

    boolean existsByOrganizationIdAndNameIgnoreCase(Long organizationId, String name);

    boolean existsByOrganizationIdAndNameIgnoreCaseAndIdNot(Long organizationId, String name, Long id);
}
