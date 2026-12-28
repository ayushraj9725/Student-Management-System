package com.student.management.students.repository;

import com.student.management.students.entity.StudentDocumentType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StudentDocumentTypeRepository extends Repository<StudentDocumentType, Long> {
    record Check(String name, String requirement, String status) {}
    record Row(Long studentId, StudentDocumentType type, Long documentId, String status, LocalDate expiryDate,
               Boolean firstTimeAdmission, Boolean categoryBenefitClaimed) {}

    StudentDocumentType save(StudentDocumentType type);

    @Query("select t from StudentDocumentType t where t.organizationId = :organizationId order by t.sortOrder, t.id")
    List<StudentDocumentType> list(@Param("organizationId") Long organizationId);

    @Query("select t from StudentDocumentType t where t.organizationId = :organizationId and t.id = :id")
    Optional<StudentDocumentType> find(@Param("organizationId") Long organizationId, @Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select t from StudentDocumentType t where t.organizationId = :organizationId and t.id = :id")
    Optional<StudentDocumentType> forUpload(@Param("organizationId") Long organizationId, @Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from StudentDocumentType t where t.organizationId = :organizationId and t.id = :id")
    Optional<StudentDocumentType> forUpdate(@Param("organizationId") Long organizationId, @Param("id") Long id);

    @Query("select count(d) > 0 from StudentDocument d where d.organizationId = :organizationId and d.documentTypeId = :id")
    boolean inUse(@Param("organizationId") Long organizationId, @Param("id") Long id);

    @Query("select count(t) > 0 from StudentDocumentType t where t.organizationId = :organizationId and lower(t.name) = lower(:name) and t.id <> :exceptId")
    boolean duplicate(@Param("organizationId") Long organizationId, @Param("name") String name, @Param("exceptId") Long exceptId);

    @Query("""
            select s.id, t, d.id, d.status, d.expiryDate, v.firstTimeAdmission, p.categoryBenefitClaimed from Student s
            join StudentDocumentType t on t.organizationId = :organizationId
            left join PreviousInstitution v on v.studentId = s.id and v.organizationId = :organizationId
            left join PersonalDetails p on p.studentId = s.id and p.organizationId = :organizationId
            left join StudentDocument d on d.documentTypeId = t.id and d.organizationId = :organizationId
              and d.studentId = s.id
            where s.organizationId = :organizationId and s.id in :ids and s.pseudonymisedAt is null
              and (t.active = true or d.id is not null) order by s.id, t.sortOrder, t.id
            """)
    List<Row> checklist(@Param("organizationId") Long organizationId, @Param("ids") Collection<Long> ids);
}
