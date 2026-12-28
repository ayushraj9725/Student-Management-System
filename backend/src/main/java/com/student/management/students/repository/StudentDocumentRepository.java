package com.student.management.students.repository;

import com.student.management.students.entity.StudentDocument;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface StudentDocumentRepository extends Repository<StudentDocument, Long> {
    StudentDocument save(StudentDocument document);

    @Query("select d from StudentDocument d where d.organizationId = :organizationId and d.studentId = :studentId and d.id = :id")
    Optional<StudentDocument> find(@Param("organizationId") Long organizationId, @Param("studentId") Long studentId,
                                   @Param("id") Long id);

    @Query("select d from StudentDocument d where d.organizationId = :organizationId and d.studentId = :studentId and d.documentTypeId = :type")
    Optional<StudentDocument> byType(@Param("organizationId") Long organizationId, @Param("studentId") Long studentId,
                                     @Param("type") Long type);
}
