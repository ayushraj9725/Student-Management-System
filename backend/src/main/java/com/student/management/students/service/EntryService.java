package com.student.management.students.service;

import com.student.management.shared.dto.PageResponse;
import com.student.management.students.dto.request.DocumentRequest.Upload;
import com.student.management.students.dto.request.EntryRequest;
import com.student.management.students.dto.response.EntryResponse.*;
import com.student.management.students.dto.response.StudentResponse;
import java.util.UUID;

public interface EntryService {
    Options options(String slug);
    PageResponse<Summary> list(String slug, int page);
    Draft read(String slug, UUID reference);
    Draft save(String slug, UUID reference, EntryRequest.Draft input);
    Draft attach(String slug, UUID reference, Long typeId, Upload input);
    Draft remove(String slug, UUID reference, Long typeId, Long version);
    void discard(String slug, UUID reference, Long version);
    StudentResponse submit(String slug, UUID reference, EntryRequest.Confirm input);
}
