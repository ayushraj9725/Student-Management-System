package com.student.management.students.service;

import com.student.management.students.dto.request.ProfileRequest;
import com.student.management.students.dto.request.CreateStudentRequest.ParentContact;
import com.student.management.students.dto.response.FieldResponse.Answer;
import com.student.management.students.dto.response.StudentProfile.Data;
import com.student.management.students.dto.response.StudentProfile.Section;
import com.student.management.students.entity.Student;
import com.student.management.students.security.StudentSection;
import com.student.management.students.validation.ProfileFields.Change;

import java.util.List;

/** Section operations inside an authorized profile transaction. */
public interface ProfileSectionService {
    /** Create the initial sections, primary contact and scores for a newly registered student. */
    void initialize(Student student, ParentContact parent, String mobile);

    StudentSection section(ProfileRequest.Data request);

    Data read(Student student, StudentSection section, boolean admin);

    /** Update the request's change set and completion snapshot from the merged section. */
    Data edit(Student student, ProfileRequest.Data request, List<Change> changes, boolean admin,
              ProfileCompletionService.Snapshot snapshot);

    Section response(Student student, StudentSection section, boolean canUpdate, boolean college, Data data,
                     List<Answer> customFields);
}