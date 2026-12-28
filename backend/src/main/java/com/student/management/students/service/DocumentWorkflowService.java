package com.student.management.students.service;

import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.students.dto.request.DocumentRequest.Review;
import com.student.management.students.dto.request.DocumentRequest.Upload;
import com.student.management.students.dto.response.DocumentResponse.Change;
import com.student.management.students.entity.Student;
import com.student.management.students.entity.StudentDocument;
import com.student.management.students.entity.StudentDocumentType;
import com.student.management.students.validation.DocumentUpload;

/** Mutations run under the caller's tenant-scoped profile lock. */
public interface DocumentWorkflowService {
    Change upload(Caller caller, Student student, StudentDocumentType type, Upload input, DocumentUpload content);
    Change review(Caller caller, Student student, StudentDocumentType type, StudentDocument document, Review input);
}
