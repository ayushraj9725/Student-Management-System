package com.student.management.students.repository;

import com.student.management.students.entity.HealthDetails;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface HealthDetailsRepository extends Repository<HealthDetails, Long> {

    HealthDetails save(HealthDetails health);

    @Query("select h from HealthDetails h where h.organizationId = :organizationId and h.studentId = :studentId")
    HealthDetails findByOrganizationIdAndStudentId(@Param("organizationId") Long organizationId, @Param("studentId") Long studentId);

    record Requirements(String specialNeeds, Boolean consent, String disabilityType, String disabilityPercent,
                        String certificate, Boolean firstTimeAdmission) {}

    /** Only inputs that can change readiness independently of the edited section. */
    @Query("""
            select p.specialNeeds, h.emergencyTreatmentConsent, h.disabilityType, h.disabilityPercent,
                   h.disabilityCertificateDetails, prev.firstTimeAdmission
            from HealthDetails h
            join PersonalDetails p on p.organizationId = h.organizationId and p.studentId = h.studentId
            join PreviousInstitution prev on prev.organizationId = h.organizationId and prev.studentId = h.studentId
            where h.organizationId = :organizationId and h.studentId = :studentId
            """)
    Requirements requirements(@Param("organizationId") Long organizationId, @Param("studentId") Long studentId);
}
