package com.student.management.students.service;

import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.students.dto.request.DocumentRequest.Upload;
import com.student.management.students.dto.response.EntryResponse.File;
import com.student.management.students.entity.EntryDraft;
import java.util.List;

public interface EntryFileService {
    List<File> files(EntryDraft draft);
    void replace(EntryDraft draft, Long typeId, Upload input);
    void publish(Caller caller, EntryDraft draft, Long studentId);
    void clear(EntryDraft draft);
}
