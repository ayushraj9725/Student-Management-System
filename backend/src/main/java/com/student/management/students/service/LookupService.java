package com.student.management.students.service;

import com.student.management.shared.dto.PageResponse;
import com.student.management.students.dto.request.LookupRequest;
import com.student.management.students.dto.response.FieldResponse.Choice;
import com.student.management.students.validation.ProfileFields.Change;

import java.util.List;

public interface LookupService {
    PageResponse<Choice> list(String slug, String listCode, boolean includeInactive, int page, int size);
    Choice create(String slug, String listCode, LookupRequest input);
    Choice update(String slug, String listCode, String code, LookupRequest input);
    void validateChanges(Long organizationId, List<Change> changes);
}
