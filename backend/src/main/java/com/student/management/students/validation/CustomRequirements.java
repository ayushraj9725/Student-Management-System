package com.student.management.students.validation;

import com.student.management.students.dto.response.StudentProfile.Progress;
import com.student.management.students.repository.CustomFieldValueRepository.Requirement;
import com.student.management.students.security.StudentSection;

import java.util.*;

/** Index one page's required fields and answer presence, never the answers themselves. */
public final class CustomRequirements {
    private final Map<StudentSection, List<Requirement>> bySection = new EnumMap<>(StudentSection.class);
    private final Map<Long, Set<Long>> answered = new HashMap<>();

    public CustomRequirements(List<Requirement> rows) {
        var fields = new LinkedHashMap<Long, Requirement>();
        for (var row : rows) {
            fields.putIfAbsent(row.fieldId(), row);
            if (row.answeredBy() != null) {
                answered.computeIfAbsent(row.answeredBy(), ignored -> new HashSet<>()).add(row.fieldId());
            }
        }
        if (fields.isEmpty()) return;
        for (var section : StudentSection.values()) {
            var required = fields.values().stream().filter(field -> section.fieldSection().equals(field.section())).toList();
            if (!required.isEmpty()) bySection.put(section, required);
        }
    }

    /** Keep base scores independent of settings. A missing extra answer prevents 100% without adding weight. */
    public void include(Long studentId, Map<StudentSection, Progress> sections) {
        var answers = answered.getOrDefault(studentId, Set.of());
        bySection.forEach((section, required) -> {
            var missing = required.stream().filter(field -> !answers.contains(field.fieldId())).map(Requirement::label).toList();
            if (section == StudentSection.CUSTOM) {
                int percent = Math.round(100f * (required.size() - missing.size()) / required.size());
                sections.put(section, new Progress(percent, missing));
            } else if (!missing.isEmpty() && sections.containsKey(section)) {
                var base = sections.get(section);
                var combined = new ArrayList<>(base.missingItems());
                combined.addAll(missing);
                sections.put(section, new Progress(Math.min(99, base.percent()), List.copyOf(combined)));
            }
        });
    }
}
