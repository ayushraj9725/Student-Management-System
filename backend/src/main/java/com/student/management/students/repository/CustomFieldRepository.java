package com.student.management.students.repository;

import com.student.management.students.entity.CustomField;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CustomFieldRepository extends Repository<CustomField, Long> {
    CustomField save(CustomField field);

    @Query("""
            select f from CustomField f where f.organizationId = :organizationId
            order by f.retired, f.sortOrder, f.code
            """)
    Page<CustomField> list(@Param("organizationId") Long organizationId, Pageable page);

    @Query("select f.activeSlot from CustomField f where f.organizationId = :organizationId and not f.retired")
    List<Integer> occupiedSlots(@Param("organizationId") Long organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from CustomField f where f.organizationId = :organizationId and f.code = :code")
    Optional<CustomField> forUpdate(@Param("organizationId") Long organizationId, @Param("code") String code);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("""
            select f from CustomField f where f.organizationId = :organizationId and f.section = :section
            and not f.retired order by f.sortOrder, f.code
            """)
    List<CustomField> forEntry(@Param("organizationId") Long organizationId, @Param("section") String section);

    @Query("select count(v) > 0 from CustomFieldValue v where v.organizationId = :organizationId and v.customFieldId = :fieldId")
    boolean inUse(@Param("organizationId") Long organizationId, @Param("fieldId") Long fieldId);
}
