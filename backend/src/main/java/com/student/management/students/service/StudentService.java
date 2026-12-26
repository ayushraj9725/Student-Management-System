package com.student.management.students.service;

import com.student.management.shared.dto.PageResponse;
import com.student.management.students.dto.request.ChangeStatusRequest;
import com.student.management.students.dto.request.CreateStudentRequest;
import com.student.management.students.dto.request.DuplicateCheckRequest;
import com.student.management.students.dto.response.DuplicateMatch;
import com.student.management.students.dto.response.StudentResponse;
import com.student.management.students.enums.StudentStatus;

import java.util.List;

public interface StudentService {
    /** Register a student, primary contact and initial profile atomically. */
    StudentResponse create(String slug, CreateStudentRequest request);

    /** Search the verified tenant's directory with bounded pagination. */
    PageResponse<StudentResponse> search(String slug, String q, StudentStatus status, Long standardId, int page, int size);

    /** Return the visible student header, including inactive class references. */
    StudentResponse get(String slug, Long id);

    /** Suggest possible duplicates without recording an override. */
    List<DuplicateMatch> duplicateCheck(String slug, DuplicateCheckRequest request);

    /** Apply a permitted versioned transition and record its history. */
    StudentResponse changeStatus(String slug, Long id, ChangeStatusRequest request);
}