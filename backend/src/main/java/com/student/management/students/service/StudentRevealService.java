package com.student.management.students.service;

import com.student.management.students.dto.request.RevealRequest;
import com.student.management.students.dto.response.RevealedField;

public interface StudentRevealService {
    RevealedField reveal(String slug, Long studentId, RevealRequest request);
}
