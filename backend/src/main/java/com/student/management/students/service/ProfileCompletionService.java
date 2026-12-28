package com.student.management.students.service;

import com.student.management.students.dto.response.StudentProfile.Completion;
import com.student.management.students.dto.response.StudentProfile.Progress;
import com.student.management.students.entity.HealthDetails;
import com.student.management.students.entity.PersonalDetails;
import com.student.management.students.entity.PreviousInstitution;
import com.student.management.students.entity.SectionCompletion;
import com.student.management.students.entity.Student;
import com.student.management.students.security.StudentSection;

import java.util.List;
import java.util.Map;
import java.util.Set;

public interface ProfileCompletionService {
    /** Request-local state, loaded before edits so queries cannot flush a partial identity change. */
    interface Snapshot {
        Map<String, SectionCompletion> rows();
        Map<StudentSection, Progress> sections();
        void update(StudentSection section, Progress progress);
        void updateHealth(String specialNeeds);
        void updateHealth(HealthDetails details);
        void updateDocumentCondition(StudentSection section, Boolean value);
    }

    Snapshot prepare(Student student, StudentSection editing);

    /** Store the initial scores during registration. */
    void initialize(Student student, PersonalDetails details);

    /** Persist the updated sections and overall readiness together. */
    void refresh(Student student, Snapshot snapshot);

    Completion read(Student student, Set<StudentSection> readable);

    Map<Long, Progress> liveScores(Long organizationId, List<Long> studentIds);

    Map<Long, Map<StudentSection, Progress>> liveSections(Long organizationId, List<Long> studentIds);

    Progress previousProgress(Student student, PreviousInstitution institution);
}