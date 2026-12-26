package com.student.management.students.repository;

import com.student.management.students.entity.PersonalDetails;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface PersonalDetailsRepository extends Repository<PersonalDetails, Long> {

    PersonalDetails save(PersonalDetails personal);

    @Query("select p from PersonalDetails p where p.organizationId = :organizationId and p.studentId = :studentId")
    PersonalDetails findByOrganizationIdAndStudentId(@Param("organizationId") Long organizationId, @Param("studentId") Long studentId);
}
