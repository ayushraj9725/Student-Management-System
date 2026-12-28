package com.student.management.students.service;

import com.student.management.students.dto.request.Patch;
import com.student.management.students.dto.response.FieldResponse.Answer;
import com.student.management.students.dto.response.StudentProfile.Data;
import com.student.management.students.entity.Student;
import com.student.management.students.security.StudentSection;
import com.student.management.students.validation.ProfileFields.Change;

import java.util.List;
import java.util.Map;

/** Called inside a section-authorized profile transaction. */
public interface CustomAnswerService {
    List<Answer> read(Student student, StudentSection section);
    List<Answer> edit(Student student, StudentSection section, Data data, Patch<Map<String, Object>> patch,
                      List<Change> changes);
}
