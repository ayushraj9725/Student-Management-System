package com.student.management.students.repository;

import com.student.management.students.entity.StudentStatusHistory;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StudentStatusHistoryRepository extends Repository<StudentStatusHistory, Long> {

    StudentStatusHistory save(StudentStatusHistory history);

    @Query("""
            select h from StudentStatusHistory h where h.organizationId = :organizationId and h.studentId = :studentId
            order by h.changedAt, h.id
            """)
    List<StudentStatusHistory> findAllByOrganizationIdAndStudentIdOrderByChangedAtAscIdAsc(
            @Param("organizationId") Long organizationId, @Param("studentId") Long studentId);
}
