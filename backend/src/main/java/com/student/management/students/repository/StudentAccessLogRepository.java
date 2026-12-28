package com.student.management.students.repository;

import com.student.management.students.entity.StudentAccessLog;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.ZonedDateTime;

public interface StudentAccessLogRepository extends Repository<StudentAccessLog, Long> {
    StudentAccessLog save(StudentAccessLog entry);

    @Query("""
            select count(a) > 0 from StudentAccessLog a where a.organizationId = :organizationId
            and a.userId = :userId and a.studentId = :studentId and a.action = 'DOCUMENT_LINK'
            and a.fieldCode = :digest and a.accessedAt > :after
            """)
    boolean validGrant(@Param("organizationId") Long organizationId, @Param("userId") Long userId,
                       @Param("studentId") Long studentId, @Param("digest") String digest, @Param("after") ZonedDateTime after);
}
