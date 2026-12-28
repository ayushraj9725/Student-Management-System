package com.student.management.students.repository;

import com.student.management.students.entity.StudentChangeLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Set;

public interface StudentChangeLogRepository extends Repository<StudentChangeLog, Long> {
    StudentChangeLog save(StudentChangeLog change);

    @Query("""
            select c from StudentChangeLog c where c.organizationId = :organizationId and c.studentId = :studentId
              and c.section in :sections and (:admin = true or c.fieldCode not like '%.custodyNote')
              and (:counselling = true or c.fieldCode <> 'health.counsellingNote')
            order by c.changedAt desc, c.id desc
            """)
    Page<StudentChangeLog> history(@Param("organizationId") Long organizationId, @Param("studentId") Long studentId,
                                   @Param("sections") Set<String> sections, @Param("admin") boolean admin,
                                   @Param("counselling") boolean counselling, Pageable pageable);
}
