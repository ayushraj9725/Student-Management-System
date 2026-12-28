package com.student.management.students.service;

import com.student.management.shared.dto.PageResponse;
import com.student.management.students.dto.request.ProfileRequest;
import com.student.management.students.dto.response.StudentProfile.*;

public interface StudentProfileService {
    /** Return one masked section and the caller's current edit rights. */
    Section read(String slug, Long id, String path);

    /** Apply a versioned patch together with its audit trail and new completion score. */
    Section save(String slug, Long id, ProfileRequest.Edit<?> request);

    PageResponse<Measurement> measurements(String slug, Long id, int page, int size);

    /** Include missing items only for readable sections. */
    Completion completion(String slug, Long id);

    /** Page through changes visible to this caller. */
    PageResponse<Change> history(String slug, Long id, int page, int size);

    /** Find possible siblings within the school. */
    PageResponse<Sibling> siblings(String slug, Long id, int page, int size);
}