package com.student.management.students.repository;

import com.student.management.students.entity.Student;
import com.student.management.students.enums.StudentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Every method is tenant scoped and never returns pseudonymised students. */
public interface StudentRepository extends Repository<Student, Long> {

    Student save(Student student);

    @Query("""
            select s from Student s
            where s.organizationId = :organizationId and s.id = :id and s.pseudonymisedAt is null
            """)
    Optional<Student> findByIdAndOrganizationIdAndPseudonymisedAtIsNull(@Param("id") Long id,
                                                                        @Param("organizationId") Long organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Student s where s.organizationId = :organizationId and s.id = :id and s.pseudonymisedAt is null")
    Optional<Student> lockProfile(@Param("organizationId") Long organizationId, @Param("id") Long id);

    /** Filter before paging. Stored document scores do not reflect expiry or changes to the school's checklist. */
    @Query("""
            select s from Student s
            where s.organizationId = :organizationId and s.pseudonymisedAt is null
              and (:standardId is null or s.standardId = :standardId) and (:status is null or s.status = :status)
              and (exists (select 1 from SectionCompletion c where c.organizationId = :organizationId
                    and c.studentId = s.id and c.section in :sections and c.section <> 'DOCUMENTS' and c.percent < 100)
                or exists (select 1 from CustomField f where f.organizationId = :organizationId and f.required
                    and not f.retired and f.section in :fieldSections and not exists (
                        select 1 from CustomFieldValue v where v.organizationId = :organizationId
                        and v.customFieldId = f.id and v.studentId = s.id and v.fieldValue is not null))
                or (:documents = true and exists (
                    select 1 from StudentDocumentType t where t.organizationId = :organizationId and t.active
                    and (t.requirement = 'M' or (t.requirement = 'C' and (
                        (t.conditionCode = 'PREVIOUS_SCHOOL' and exists (select 1 from PreviousInstitution p
                            where p.organizationId = :organizationId and p.studentId = s.id and p.firstTimeAdmission = false))
                        or (t.conditionCode = 'CATEGORY_BENEFIT' and exists (select 1 from PersonalDetails p
                            where p.organizationId = :organizationId and p.studentId = s.id and p.categoryBenefitClaimed = true)))))
                    and not exists (select 1 from StudentDocument d where d.organizationId = :organizationId
                        and d.studentId = s.id and d.documentTypeId = t.id and d.status = 'VERIFIED'
                        and (d.expiryDate is null or d.expiryDate >= :today)))))
            order by s.lastName, s.firstName, s.id
            """)
    Page<Student> incomplete(@Param("organizationId") Long organizationId, @Param("standardId") Long standardId,
                             @Param("status") StudentStatus status, @Param("sections") List<String> sections,
                             @Param("fieldSections") List<String> fieldSections, @Param("documents") boolean documents,
                             @Param("today") LocalDate today, Pageable page);

    @Query("""
            select s from Student s where s.organizationId = :organizationId and s.id <> :id
              and s.pseudonymisedAt is null and exists (
                select 1 from ParentDetails p where p.organizationId = :organizationId and p.studentId = s.id
                  and p.relationship in ('FATHER','MOTHER')
                  and p.mobile in (select q.mobile from ParentDetails q where q.organizationId = :organizationId
                      and q.relationship in ('FATHER','MOTHER')
                      and q.studentId = :id and q.mobile is not null and q.mobile <> ''))
            order by s.fullName, s.id
            """)
    Page<Student> siblings(@Param("organizationId") Long organizationId, @Param("id") Long id, Pageable pageable);

    @Query("""
            select count(s) > 0 from Student s
            where s.organizationId = :organizationId and s.admissionNumber = :admissionNumber
            """)
    boolean existsByOrganizationIdAndAdmissionNumber(@Param("organizationId") Long organizationId,
                                                     @Param("admissionNumber") String admissionNumber);

    /**
     * List and search. q = "" means no search text. prefix is q in lower case plus "%", mobile is q with spaces
     * and hyphens removed. Matches name starts-with, or exactly the Student ID, admission number or a parent's mobile.
     */
    @Query("""
            select s from Student s
            where s.organizationId = :organizationId and s.pseudonymisedAt is null
              and (:status is null or s.status = :status)
              and (:standardId is null or s.standardId = :standardId)
              and (:q = '' or lower(s.fullName) like :prefix or lower(s.lastName) like :prefix
                   or lower(s.firstName) like :prefix or s.studentCode = :q or s.admissionNumber = :q
                   or exists (select 1 from ParentDetails p
                              where p.organizationId = :organizationId and p.studentId = s.id and p.mobile = :mobile))
            order by s.lastName, s.firstName, s.id
            """)
    Page<Student> search(@Param("organizationId") Long organizationId, @Param("status") StudentStatus status,
                         @Param("standardId") Long standardId, @Param("q") String q,
                         @Param("prefix") String prefix, @Param("mobile") String mobile, Pageable pageable);

    /** Same school, same date of birth, same first name (lower case given) and a parent with this mobile. */
    @Query("""
            select s from Student s
            where s.organizationId = :organizationId and s.pseudonymisedAt is null
              and s.dateOfBirth = :dateOfBirth and lower(s.firstName) = :firstName
              and exists (select 1 from ParentDetails p
                          where p.organizationId = :organizationId and p.studentId = s.id and p.mobile = :mobile)
            order by s.id
            """)
    List<Student> findPossibleDuplicates(@Param("organizationId") Long organizationId,
                                         @Param("dateOfBirth") LocalDate dateOfBirth,
                                         @Param("firstName") String firstName,
                                         @Param("mobile") String mobile, Pageable limit);
}
