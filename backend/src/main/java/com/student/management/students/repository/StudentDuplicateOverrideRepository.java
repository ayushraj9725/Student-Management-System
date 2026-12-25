package com.student.management.students.repository;

import com.student.management.students.entity.StudentDuplicateOverride;
import org.springframework.data.repository.Repository;

import java.util.List;

public interface StudentDuplicateOverrideRepository extends Repository<StudentDuplicateOverride, Long> {

    StudentDuplicateOverride save(StudentDuplicateOverride override);

    List<StudentDuplicateOverride> findAllByOrganizationIdAndStudentId(Long organizationId, Long studentId);
}
