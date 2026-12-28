package com.student.management.students.service;

import com.student.management.platform.api.OrganizationCreated;
import com.student.management.students.dto.request.DocumentRequest;
import com.student.management.students.dto.response.DocumentResponse.Policy;
import com.student.management.students.dto.response.DocumentResponse.Type;

import java.util.List;

public interface DocumentTypeService {
    void provision(OrganizationCreated event);
    List<Type> list(String slug);
    Type create(String slug, DocumentRequest.Type input);
    Type update(String slug, Long id, DocumentRequest.Type input);
    Policy policy(String slug);
    Policy updatePolicy(String slug, DocumentRequest.Policy input);
}
