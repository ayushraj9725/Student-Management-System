package com.student.management.students.mapper;

import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.students.api.StudentDirectoryApi.RegistrationState;
import com.student.management.students.api.StudentSummary;
import com.student.management.students.dto.request.CreateStudentRequest;
import com.student.management.students.dto.request.StandardRequest;
import com.student.management.students.dto.response.CompletionRow;
import com.student.management.students.dto.response.DuplicateMatch;
import com.student.management.students.dto.response.StandardResponse;
import com.student.management.students.dto.response.StudentProfile.Completion;
import com.student.management.students.dto.response.StudentProfile.Progress;
import com.student.management.students.dto.response.StudentProfile.Sibling;
import com.student.management.students.dto.response.StudentResponse;
import com.student.management.students.entity.ParentDetails;
import com.student.management.students.entity.Student;
import com.student.management.students.entity.StudentStandard;
import com.student.management.students.entity.StudentDuplicateOverride;
import com.student.management.students.entity.StudentStatusHistory;
import com.student.management.students.enums.StudentStatus;
import org.mapstruct.*;

import java.time.ZonedDateTime;
import java.util.Map;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface StudentMapper {
    StudentResponse student(Student student, String standardName);

    @Mapping(target = "completionPercent", source = "percent")
    CompletionRow completionRow(Student student, String standardName, int percent, Map<String, Progress> sections);

    @Mapping(target = "completionPercent", source = "score.percent")
    @Mapping(target = "readyForRegistration", expression = "java(score.missingItems().isEmpty())")
    StudentResponse student(Student student, String standardName, Progress score);
    StandardResponse standard(StudentStandard standard);
    DuplicateMatch duplicate(Student student, String standardName);
    StudentSummary summary(Student student);
    Sibling sibling(Student student);

    RegistrationState registrationState(Completion state);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "changedBy", source = "caller.userId")
    StudentStatusHistory statusChange(Caller caller, Long studentId, StudentStatus fromStatus, StudentStatus toStatus,
                                      String reason, ZonedDateTime changedAt);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "overriddenBy", source = "caller.userId")
    StudentDuplicateOverride override(Caller caller, Long studentId, Long matchedStudentId, String reason,
                                      ZonedDateTime overriddenAt);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "organizationId", source = "organizationId")
    @Mapping(target = "status", constant = "ACTIVE")
    @Mapping(target = "standardId", source = "request.standardId")
    @Mapping(target = "firstName", source = "request.firstName", qualifiedByName = "trimmed")
    @Mapping(target = "middleName", source = "request.middleName", qualifiedByName = "trimmed")
    @Mapping(target = "lastName", source = "request.lastName", qualifiedByName = "trimmed")
    @Mapping(target = "singleName", source = "request.singleName", defaultValue = "false")
    @Mapping(target = "admissionNumber", source = "request.admissionNumber", qualifiedByName = "trimmed")
    @Mapping(target = "dateOfBirth", source = "request.dateOfBirth")
    @Mapping(target = "gender", source = "request.gender")
    Student newStudent(Long organizationId, CreateStudentRequest request);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "organizationId", source = "organizationId")
    @Mapping(target = "studentId", source = "studentId")
    @Mapping(target = "relationship", source = "parent.relationship")
    @Mapping(target = "fullName", source = "parent.fullName", qualifiedByName = "trimmed")
    @Mapping(target = "mobile", source = "mobile")
    @Mapping(target = "primary", constant = "true")
    ParentDetails primaryContact(Long organizationId, Long studentId, CreateStudentRequest.ParentContact parent, String mobile);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "organizationId", source = "organizationId")
    @Mapping(target = "name", source = "name")
    @Mapping(target = "active", source = "active")
    @Mapping(target = "sortOrder", source = "sortOrder")
    StudentStandard newStandard(Long organizationId, String name, boolean active, int sortOrder);

    @BeanMapping(ignoreByDefault = true, nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "name", source = "name")
    @Mapping(target = "active", source = "request.active")
    @Mapping(target = "sortOrder", source = "request.sortOrder")
    void updateStandard(@MappingTarget StudentStandard standard, String name, StandardRequest request);

    @Named("trimmed")
    default String trimmed(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
