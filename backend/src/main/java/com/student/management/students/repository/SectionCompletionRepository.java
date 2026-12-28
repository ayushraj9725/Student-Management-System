package com.student.management.students.repository;

import com.student.management.students.entity.SectionCompletion;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SectionCompletionRepository extends Repository<SectionCompletion, Long> {
    SectionCompletion save(SectionCompletion section);

    @Query("select c from SectionCompletion c where c.organizationId = :organizationId and c.studentId in :ids and c.section <> 'OVERALL'")
    List<SectionCompletion> scores(@Param("organizationId") Long organizationId, @Param("ids") List<Long> ids);

    @Query("select c from SectionCompletion c where c.organizationId = :organizationId and c.studentId = :studentId")
    List<SectionCompletion> findAllByOrganizationIdAndStudentId(@Param("organizationId") Long organizationId,
                                                               @Param("studentId") Long studentId);
}
