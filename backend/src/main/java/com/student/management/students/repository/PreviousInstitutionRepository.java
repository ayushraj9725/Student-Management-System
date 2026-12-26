package com.student.management.students.repository;

import com.student.management.students.entity.PreviousInstitution;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface PreviousInstitutionRepository extends Repository<PreviousInstitution, Long> {

    PreviousInstitution save(PreviousInstitution previous);

    @Query("select p from PreviousInstitution p where p.organizationId = :organizationId and p.studentId = :studentId")
    PreviousInstitution findByOrganizationIdAndStudentId(@Param("organizationId") Long organizationId,
                                                        @Param("studentId") Long studentId);
}
