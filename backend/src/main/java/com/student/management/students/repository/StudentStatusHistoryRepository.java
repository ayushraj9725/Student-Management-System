package com.student.management.students.repository;

import com.student.management.students.entity.StudentStatusHistory;
import org.springframework.data.repository.Repository;

import java.util.List;

public interface StudentStatusHistoryRepository extends Repository<StudentStatusHistory, Long> {

    StudentStatusHistory save(StudentStatusHistory history);

    List<StudentStatusHistory> findAllByOrganizationIdAndStudentIdOrderByChangedAtAscIdAsc(Long organizationId, Long studentId);
}
