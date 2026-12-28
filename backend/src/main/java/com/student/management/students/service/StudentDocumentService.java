package com.student.management.students.service;

import com.student.management.shared.dto.PageResponse;
import com.student.management.students.dto.request.DocumentRequest.Review;
import com.student.management.students.dto.request.DocumentRequest.Upload;
import com.student.management.students.dto.response.DocumentResponse.*;

public interface StudentDocumentService {
    Checklist checklist(String slug, Long studentId);
    Change upload(String slug, Long studentId, Long typeId, Upload input);
    Change review(String slug, Long studentId, Long documentId, Review input);
    PageResponse<FileVersion> versions(String slug, Long studentId, Long documentId, int page, int size);
    Link link(String slug, Long studentId, Long documentId, Long fileId);
    Download download(String slug, Long studentId, Long documentId, Long fileId, String token);
}
