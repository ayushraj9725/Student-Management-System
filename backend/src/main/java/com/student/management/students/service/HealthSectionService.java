package com.student.management.students.service;

import com.student.management.shared.dto.PageResponse;
import com.student.management.students.dto.request.ProfileRequest;
import com.student.management.students.dto.response.StudentProfile.Health;
import com.student.management.students.dto.response.StudentProfile.Measurement;
import com.student.management.students.entity.Student;
import com.student.management.students.validation.ProfileFields.Change;
import org.springframework.data.domain.Pageable;

import java.util.List;

/** Called only after the profile service authorizes Health and resolves the tenant's student. */
public interface HealthSectionService {
    Health read(Student student);

    Health edit(Student student, ProfileRequest.Health data, List<Change> changes, ProfileCompletionService.Snapshot snapshot);

    PageResponse<Measurement> measurements(Student student, Pageable pageable);
}
