package com.student.management.students.repository;

import com.student.management.students.entity.CustomField;
import com.student.management.students.entity.CustomFieldValue;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CustomFieldValueRepository extends Repository<CustomFieldValue, Long> {
    record Entry(CustomField field, CustomFieldValue answer) {}
    record Requirement(Long fieldId, String section, String label, Long answeredBy) {}

    CustomFieldValue save(CustomFieldValue value);

    @Query("""
            select f, v from CustomField f left join CustomFieldValue v
              on v.organizationId = :organizationId and v.customFieldId = f.id and v.studentId = :studentId
            where f.organizationId = :organizationId and not f.retired and f.sensitive and f.code = :code
            """)
    Optional<Entry> sensitiveEntry(@Param("organizationId") Long organizationId, @Param("studentId") Long studentId,
                                   @Param("code") String code);

    @Query("""
            select f, v from CustomField f left join CustomFieldValue v
              on v.organizationId = :organizationId and v.customFieldId = f.id and v.studentId = :studentId
            where f.organizationId = :organizationId and not f.retired and f.section = :section
            order by f.sortOrder, f.code
            """)
    List<Entry> entries(@Param("organizationId") Long organizationId, @Param("studentId") Long studentId,
                        @Param("section") String section);

    @Query("""
            select f, v from CustomField f left join CustomFieldValue v
              on v.organizationId = :organizationId and v.customFieldId = f.id and v.studentId = :studentId
            where f.organizationId = :organizationId and not f.retired and f.section in :sections
            order by f.sortOrder, f.code
            """)
    List<Entry> reportEntries(@Param("organizationId") Long organizationId, @Param("studentId") Long studentId,
                              @Param("sections") List<String> sections);

    @Query("""
            select v from CustomFieldValue v where v.organizationId = :organizationId
            and v.studentId = :studentId and v.customFieldId in :fieldIds
            """)
    List<CustomFieldValue> existing(@Param("organizationId") Long organizationId, @Param("studentId") Long studentId,
                                    @Param("fieldIds") List<Long> fieldIds);

    @Query("""
            select f.id, f.section, f.label, v.studentId from CustomField f left join CustomFieldValue v
              on v.organizationId = :organizationId and v.customFieldId = f.id
              and v.studentId in :studentIds and v.fieldValue is not null
            where f.organizationId = :organizationId and not f.retired and f.required
            order by f.sortOrder, f.code
            """)
    List<Requirement> requirements(@Param("organizationId") Long organizationId, @Param("studentIds") List<Long> studentIds);
}
