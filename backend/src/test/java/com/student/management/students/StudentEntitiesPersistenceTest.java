package com.student.management.students;

import com.student.management.platform.entity.Organization;
import com.student.management.platform.enums.InstitutionType;
import com.student.management.students.entity.HealthDetails;
import com.student.management.students.entity.LookupValue;
import com.student.management.students.entity.ParentDetails;
import com.student.management.students.entity.Student;
import com.student.management.students.enums.StudentStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@ActiveProfiles("h2")
class StudentEntitiesPersistenceTest {

    @Autowired
    EntityManager em;

    private Student newStudent(long org, String code) {
        Student s = new Student();
        s.setOrganizationId(org);
        s.setStudentCode(code);
        s.setStandardId(1L);
        s.setFirstName("Aarav");
        s.setLastName("Sharma");
        s.setFullName("Aarav Sharma");
        s.setDateOfBirth(LocalDate.of(2016, 5, 12));
        s.setGender("MALE");
        return s;
    }

    @Test
    void studentSavesWithDefaultsAuditColumnsAndVersion() {
        Student s = newStudent(1L, "STU-1");
        em.persist(s);
        em.flush();
        em.clear();
        Student loaded = em.find(Student.class, s.getId());
        assertEquals(StudentStatus.APPLICANT, loaded.getStatus());
        assertEquals(0, loaded.getCompletionPercent());
        assertFalse(loaded.isMedicalAlert());
        assertNotNull(loaded.getCreatedAt());
        assertEquals(1L, loaded.getOrganizationId());
        assertEquals(0L, loaded.getVersion());
        loaded.setAdmissionNumber("A-10");
        em.flush();
        assertEquals(1L, loaded.getVersion(), "every update moves the optimistic-lock version");
    }

    @Test
    void sensitiveAndPlainSectionValuesRoundTrip() {
        Student s = newStudent(1L, "STU-2");
        em.persist(s);
        HealthDetails h = new HealthDetails();
        h.setOrganizationId(1L);
        h.setStudentId(s.getId());
        h.setAllergies("Peanuts");
        h.setEmergencyTreatmentConsent(true);
        em.persist(h);
        ParentDetails p = new ParentDetails();
        p.setOrganizationId(1L);
        p.setStudentId(s.getId());
        p.setRelationship("FATHER");
        p.setPrimary(true);
        p.setMobile("9876543210");
        p.setAnnualIncome("500000");
        em.persist(p);
        em.flush();
        em.clear();
        assertEquals("Peanuts", em.find(HealthDetails.class, h.getId()).getAllergies());
        ParentDetails loaded = em.find(ParentDetails.class, p.getId());
        assertTrue(loaded.isPrimary());
        assertFalse(loaded.isFeePayer());
        assertEquals("500000", loaded.getAnnualIncome());
    }

    @Test
    void globalLookupValueHasNoOrganization() {
        LookupValue v = new LookupValue();
        v.setListCode("NATIONALITY");
        v.setCode("IN");
        v.setLabel("Indian");
        em.persist(v);
        em.flush();
        em.clear();
        assertNull(em.find(LookupValue.class, v.getId()).getOrganizationId());
    }

    @Test
    void newOrganizationsAreSchoolsByDefault() {
        Organization org = Organization.builder().name("Sunrise").slug("sunrise").planId(1L).contactEmail("a@b.io").build();
        assertEquals(InstitutionType.SCHOOL, org.getInstitutionType());
        assertEquals(InstitutionType.SCHOOL,
                new Organization("Sunrise", "sunrise", 1L, null, "a@b.io").getInstitutionType());
    }
}
