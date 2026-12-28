package com.student.management.students.service;

import com.student.management.shared.dto.PageResponse;
import com.student.management.students.dto.request.CustomFieldRequest;
import com.student.management.students.dto.response.FieldResponse.Definition;

public interface CustomFieldService {
    PageResponse<Definition> list(String slug, int page, int size);
    Definition create(String slug, CustomFieldRequest input);
    Definition update(String slug, String code, CustomFieldRequest input);
}
