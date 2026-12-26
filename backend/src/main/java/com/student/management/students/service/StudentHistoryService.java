package com.student.management.students.service;

import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.shared.dto.PageResponse;
import com.student.management.students.dto.response.StudentProfile.Change;
import com.student.management.students.security.StudentSection;
import com.student.management.students.validation.ProfileFields;

import java.util.List;
import java.util.Set;

public interface StudentHistoryService {
    /** Filter by section and custody permissions before pagination. */
    PageResponse<Change> read(Caller caller, Long id, Set<StudentSection> allowed, boolean admin, int page, int size);

    /** Validate identity change reasons and append the audit entries in the profile transaction. */
    void record(Caller caller, Long id, StudentSection section, List<ProfileFields.Change> changes, String suppliedReason);
}