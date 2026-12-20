package com.student.management.communication.catalog;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CommunicationEventCatalog {
    IAM_ROLE_ASSIGNED("IAM_GOVERNANCE", "Role or group assignment changed", true),
    IAM_MEMBERSHIP_STATUS_CHANGED("IAM_GOVERNANCE", "Membership status changed", true),
    STUDENT_ENROLLED("STUDENT_MANAGEMENT", "Student enrolled", true),
    STUDENT_STATUS_UPDATED("STUDENT_MANAGEMENT", "Student status updated", false),
    STAFF_ONBOARDED("STAFF_MANAGEMENT", "Staff profile created", true),
    STAFF_LEAVE_DECISION("STAFF_MANAGEMENT", "Leave request decision", true),
    ACADEMIC_TIMETABLE_PUBLISHED("ACADEMIC_MANAGEMENT", "Timetable published", false),
    ACADEMIC_SCHEDULE_CHANGED("ACADEMIC_MANAGEMENT", "Schedule changed", true),
    ATTENDANCE_ABSENT("ATTENDANCE", "Student marked absent", true),
    ATTENDANCE_LOW_WARNING("ATTENDANCE", "Low attendance warning", true),
    FEE_DUE_REMINDER("FEES_FINANCE", "Fee due reminder", true),
    FEE_PAYMENT_RECEIPT("FEES_FINANCE", "Fee payment receipt", true),
    EXAM_SCHEDULE_PUBLISHED("EXAMINATIONS", "Exam schedule published", false),
    EXAM_RESULTS_PUBLISHED("EXAMINATIONS", "Exam results published", true),
    ADMISSION_STATUS_UPDATED("ADMISSIONS", "Admission status updated", true),
    ADMISSION_APPROVED("ADMISSIONS", "Admission approved", true),
    LIBRARY_BOOK_OVERDUE("LIBRARY", "Library item overdue", true);

    private final String moduleCode;
    private final String description;
    private final boolean emailEnabledByDefault;
}
