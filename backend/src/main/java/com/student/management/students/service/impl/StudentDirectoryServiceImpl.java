package com.student.management.students.service.impl;

import com.student.management.exception.ResourceNotFoundException;
import com.student.management.shared.context.CallerContext;
import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.students.api.StudentSummary;
import com.student.management.students.entity.Student;
import com.student.management.students.mapper.StudentMapper;
import com.student.management.students.service.ProfileCompletionService;
import com.student.management.students.service.StudentDirectoryService;
import com.student.management.students.repository.StudentRepository;
import com.student.management.students.security.StudentSection;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class StudentDirectoryServiceImpl implements StudentDirectoryService {

    private final StudentRepository students;
    private final ProfileCompletionService completion;
    private final StudentMapper mapper;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Student requireStudent(Caller caller, Long id) {
        return students.findByIdAndOrganizationIdAndPseudonymisedAtIsNull(id, caller.organizationId())
                .orElseThrow(() -> new ResourceNotFoundException("Student not found."));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<StudentSummary> findSummary(Long organizationId, Long studentId) {
        return students.findByIdAndOrganizationIdAndPseudonymisedAtIsNull(studentId, organizationId)
                .map(mapper::summary);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RegistrationState> findRegistrationState(Long organizationId, Long studentId) {
        return students.findByIdAndOrganizationIdAndPseudonymisedAtIsNull(studentId, organizationId).map(student -> {
            var state = completion.read(student, EnumSet.allOf(StudentSection.class));
            var missing = new ArrayList<String>();
            state.sections().forEach((section, progress) -> {
                if (!StudentSection.HEALTH.code().equals(section)) missing.addAll(progress.missingItems());
                else if (!progress.missingItems().isEmpty()) missing.add("Health section incomplete");
            });
            return mapper.registrationState(state, missing);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public List<StudentSummary> findSiblings(Long organizationId, Long studentId, int page, int size) {
        if (students.findByIdAndOrganizationIdAndPseudonymisedAtIsNull(studentId, organizationId).isEmpty()) return List.of();
        return students.siblings(organizationId, studentId, CallerContext.page(page, size)).stream()
                .map(mapper::summary).toList();
    }
}