package com.student.management.students.repository;

import com.student.management.students.entity.StudentDocumentType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StudentDocumentTypeRepository extends Repository<StudentDocumentType, Long> {
    record Check(String name, String requirement, String status) {}

    @Query("""
            select t.name, t.requirement, d.status from StudentDocumentType t
            left join StudentDocument d on d.documentTypeId = t.id and d.organizationId = :organizationId
              and d.studentId = :studentId
            where t.organizationId = :organizationId and t.active = true order by t.sortOrder, t.id
            """)
    List<Check> checklist(@Param("organizationId") Long organizationId, @Param("studentId") Long studentId);
}
