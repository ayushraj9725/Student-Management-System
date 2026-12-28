package com.student.management.students.service.impl;

import com.student.management.exception.BadRequestException;
import com.student.management.exception.ForbiddenException;
import com.student.management.iam.api.PermissionChecker;
import com.student.management.shared.dto.PageResponse;
import com.student.management.students.dto.request.ProfileRequest;
import com.student.management.students.dto.response.StudentProfile.Health;
import com.student.management.students.dto.response.StudentProfile.Measurement;
import com.student.management.students.entity.Student;
import com.student.management.students.mapper.ProfileMapper;
import com.student.management.students.repository.HealthDetailsRepository;
import com.student.management.students.repository.HealthMeasurementRepository;
import com.student.management.students.security.StudentPermissions;
import com.student.management.students.service.HealthSectionService;
import com.student.management.students.service.ProfileCompletionService;
import com.student.management.students.validation.HealthFields;
import com.student.management.students.validation.ProfileFields.Change;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class HealthSectionServiceImpl implements HealthSectionService {
    private final HealthDetailsRepository health;
    private final HealthMeasurementRepository measurements;
    private final ProfileMapper mapper;
    private final PermissionChecker perm;

    @Override
    public Health read(Student student) {
        var details = health.findByOrganizationIdAndStudentId(student.getOrganizationId(), student.getId());
        return mapper.health(details, student.isMedicalAlert(), perm.has(StudentPermissions.COUNSELLING));
    }

    @Override
    public Health edit(Student student, ProfileRequest.Health data, List<Change> changes, ProfileCompletionService.Snapshot snapshot) {
        boolean counselling = perm.has(StudentPermissions.COUNSELLING);
        if (data.counsellingNote() != null && !counselling) {
            throw new ForbiddenException("Counselling notes require additional permission.");
        }
        var details = health.findByOrganizationIdAndStudentId(student.getOrganizationId(), student.getId());
        HealthFields.merge(details, data, changes);
        if (data.measurement() != null) append(student, data.measurement().value(), changes);
        boolean alert = (details.getAllergies() != null && !details.getAllergies().isBlank())
                || (details.getChronicConditions() != null && !details.getChronicConditions().isBlank());
        if (student.isMedicalAlert() != alert) {
            changes.add(new Change("health.medicalAlert", Boolean.toString(student.isMedicalAlert()), Boolean.toString(alert)));
            student.setMedicalAlert(alert);
        }
        snapshot.updateHealth(details);
        return mapper.health(details, alert, counselling);
    }

    private void append(Student student, ProfileRequest.Measurement input, List<Change> changes) {
        LocalDate date = input == null || input.measuredOn() == null ? null : input.measuredOn().value();
        if (date == null || date.isBefore(student.getDateOfBirth()) || date.isAfter(LocalDate.now())) {
            throw new BadRequestException("Measurement date must be between birth and today.");
        }
        var height = HealthFields.measurement(input.heightCm());
        var weight = HealthFields.measurement(input.weightKg());
        if (height == null && weight == null) throw new BadRequestException("Enter a height or weight.");
        var saved = measurements.save(mapper.newMeasurement(student.getOrganizationId(), student.getId(), date, height, weight));
        String prefix = "health.measurement." + saved.getId() + ".";
        changes.add(new Change(prefix + "measuredOn", null, date.toString()));
        if (height != null) changes.add(new Change(prefix + "heightCm", null, height.toPlainString()));
        if (weight != null) changes.add(new Change(prefix + "weightKg", null, weight.toPlainString()));
    }

    @Override
    public PageResponse<Measurement> measurements(Student student, Pageable pageable) {
        return PageResponse.of(measurements.history(student.getOrganizationId(), student.getId(), pageable), mapper::measurement);
    }
}
