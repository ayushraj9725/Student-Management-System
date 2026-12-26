package com.student.management.students.repository;

import com.student.management.students.entity.EmergencyContact;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface EmergencyContactRepository extends Repository<EmergencyContact, Long> {

    EmergencyContact save(EmergencyContact contact);

    @Query("select e from EmergencyContact e where e.organizationId = :organizationId and e.studentId = :studentId")
    EmergencyContact findByOrganizationIdAndStudentId(@Param("organizationId") Long organizationId, @Param("studentId") Long studentId);
}
