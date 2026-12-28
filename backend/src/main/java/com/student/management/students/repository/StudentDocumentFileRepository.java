package com.student.management.students.repository;

import com.student.management.students.entity.StudentDocumentFile;
import com.student.management.students.service.StudentRetentionService.StoredFile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudentDocumentFileRepository extends Repository<StudentDocumentFile, Long> {
    StudentDocumentFile save(StudentDocumentFile file);

    @Query("select coalesce(sum(f.sizeBytes), 0) from StudentDocumentFile f where f.organizationId = :organizationId")
    long usage(@Param("organizationId") Long organizationId);

    /** Uploads are non-empty. Keep counting stored bytes until removal has succeeded. */
    @Query("""
            select f.id, s.id, d.id, f.storageKey from StudentDocumentFile f
            join StudentDocument d on d.id=f.studentDocumentId and d.organizationId=:organizationId
            join Student s on s.id=d.studentId and s.organizationId=:organizationId
            where f.organizationId=:organizationId and f.id > :afterId and f.sizeBytes > 0
            and s.pseudonymisedAt is not null order by f.id
            """)
    List<StoredFile> pendingRemoval(@Param("organizationId") Long org, @Param("afterId") long afterId, Pageable page);

    @Modifying
    @Query("""
            update StudentDocumentFile f set f.sizeBytes=0 where f.organizationId=:organizationId
            and f.id in :ids and f.sizeBytes > 0 and f.studentDocumentId in (
                select d.id from StudentDocument d join Student s on s.id=d.studentId and s.organizationId=:organizationId
                where d.organizationId=:organizationId and s.pseudonymisedAt is not null)
            """)
    int confirmRemoval(@Param("organizationId") Long org, @Param("ids") List<Long> ids);

    @Query("""
            select f from StudentDocumentFile f join StudentDocument d on d.id = f.studentDocumentId
            where f.organizationId = :organizationId and d.organizationId = :organizationId
            and d.studentId = :studentId and f.current = true
            """)
    List<StudentDocumentFile> currentFiles(@Param("organizationId") Long organizationId, @Param("studentId") Long studentId);

    @Query("""
            select f from StudentDocumentFile f join StudentDocument d on d.id = f.studentDocumentId
            join StudentDocumentType t on t.id = d.documentTypeId
            where f.organizationId = :organizationId and d.organizationId = :organizationId
              and t.organizationId = :organizationId and d.studentId = :studentId and d.id = :doc
              and t.studentPhoto and (not t.sensitive or :reveal = true) and f.current
              and f.status in ('UPLOADED', 'VERIFIED') and f.contentType in ('image/jpeg', 'image/png')
            """)
    Optional<StudentDocumentFile> photo(@Param("organizationId") Long organizationId, @Param("studentId") Long studentId,
                                        @Param("doc") Long doc, @Param("reveal") boolean reveal);

    @Query("select f from StudentDocumentFile f where f.organizationId = :organizationId and f.studentDocumentId = :doc and f.current = true")
    Optional<StudentDocumentFile> current(@Param("organizationId") Long organizationId, @Param("doc") Long doc);

    @Query("select f from StudentDocumentFile f where f.organizationId = :organizationId and f.studentDocumentId = :doc and f.id = :id")
    Optional<StudentDocumentFile> find(@Param("organizationId") Long organizationId, @Param("doc") Long doc, @Param("id") Long id);

    @Query("select f from StudentDocumentFile f where f.organizationId = :organizationId and f.studentDocumentId = :doc order by f.id desc")
    Page<StudentDocumentFile> history(@Param("organizationId") Long organizationId, @Param("doc") Long doc, Pageable page);
}
