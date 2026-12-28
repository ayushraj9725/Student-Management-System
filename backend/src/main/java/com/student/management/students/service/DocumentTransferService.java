package com.student.management.students.service;

import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.students.dto.response.DocumentResponse.Download;
import com.student.management.students.dto.response.DocumentResponse.Link;
import com.student.management.students.entity.StudentDocument;
import com.student.management.students.entity.StudentDocumentFile;
import com.student.management.students.validation.DocumentUpload;

public interface DocumentTransferService {
    StudentDocumentFile store(Caller caller, StudentDocument document, DocumentUpload upload);
    Link issue(Caller caller, String slug, Long studentId, StudentDocumentFile file);
    Download redeem(Caller caller, Long studentId, StudentDocumentFile file, String ticket);
    byte[] reportPhoto(Caller caller, Long studentId, Long documentId, boolean reveal);
}
