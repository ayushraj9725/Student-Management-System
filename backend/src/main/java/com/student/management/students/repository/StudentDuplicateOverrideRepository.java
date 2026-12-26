package com.student.management.students.repository;

import com.student.management.students.entity.StudentDuplicateOverride;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StudentDuplicateOverrideRepository extends Repository<StudentDuplicateOverride, Long> {

    StudentDuplicateOverride save(StudentDuplicateOverride override);

    @Query("select d from StudentDuplicateOverride d where d.organizationId = :organizationId and d.studentId = :studentId")
    List<StudentDuplicateOverride> findAllByOrganizationIdAndStudentId(@Param("organizationId") Long organizationId,
                                                                      @Param("studentId") Long studentId);
}
