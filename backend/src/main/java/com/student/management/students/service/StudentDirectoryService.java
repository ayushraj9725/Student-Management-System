package com.student.management.students.service;

import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.students.api.StudentDirectoryApi;
import com.student.management.students.entity.Student;

/** Other modules use only StudentDirectoryApi, never the managed student. */
public interface StudentDirectoryService extends StudentDirectoryApi {
    /** Resolve a visible student in the caller's transaction or return the same 404 for another tenant. */
    Student requireStudent(Caller caller, Long id);
}
