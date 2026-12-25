package com.student.management.students.service;

import com.student.management.students.api.StudentDirectoryApi;
import com.student.management.students.api.StudentSummary;
import com.student.management.students.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class StudentDirectoryApiImpl implements StudentDirectoryApi {

    private final StudentRepository students;

    @Override
    @Transactional(readOnly = true)
    public Optional<StudentSummary> findSummary(Long organizationId, Long studentId) {
        return students.findByIdAndOrganizationIdAndPseudonymisedAtIsNull(studentId, organizationId)
                .map(s -> new StudentSummary(s.getId(), s.getStudentCode(), s.getFullName(), s.getStatus().name(),
                        s.getStandardId(), s.isMedicalAlert()));
    }
}