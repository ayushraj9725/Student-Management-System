package com.student.management.students.service.impl;

import com.student.management.exception.BadRequestException;
import com.student.management.students.dto.request.Patch;
import com.student.management.students.dto.response.FieldResponse.Answer;
import com.student.management.students.dto.response.StudentProfile.Data;
import com.student.management.students.dto.response.StudentProfile.Health;
import com.student.management.students.entity.CustomField;
import com.student.management.students.entity.CustomFieldValue;
import com.student.management.students.entity.Student;
import com.student.management.students.mapper.FieldMapper;
import com.student.management.students.repository.CustomFieldRepository;
import com.student.management.students.repository.CustomFieldValueRepository;
import com.student.management.students.security.StudentSection;
import com.student.management.students.service.CustomAnswerService;
import com.student.management.students.validation.CustomFieldRules;
import com.student.management.students.validation.ProfileFields.Change;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class CustomAnswerServiceImpl implements CustomAnswerService {
    private final CustomFieldRepository fields;
    private final CustomFieldValueRepository values;
    private final FieldMapper mapper;

    @Override
    @Transactional(readOnly = true, propagation = Propagation.MANDATORY)
    public List<Answer> read(Student student, StudentSection section) {
        return values.entries(student.getOrganizationId(), student.getId(), section.fieldSection()).stream()
                .map(entry -> display(entry.field(), entry.answer())).toList();
    }

    /** Lock only the current section's definitions so a retirement or privacy edit cannot race a new answer. */
    @Override
    public List<Answer> edit(Student student, StudentSection section, Data data, Patch<Map<String, Object>> patch,
                             List<Change> changes) {
        if (patch == null) return read(student, section);
        var input = patch.value();
        if (input == null) throw new BadRequestException("Supply custom values as an object.");
        if (input.isEmpty()) return read(student, section);

        var definitions = fields.forEntry(student.getOrganizationId(), section.fieldSection());
        var activeCodes = definitions.stream().map(CustomField::getCode).collect(Collectors.toSet());
        if (!activeCodes.containsAll(input.keySet())) {
            throw new BadRequestException("Use active custom fields from this section only.");
        }

        var ids = definitions.stream().map(CustomField::getId).toList();
        var existing = values.existing(student.getOrganizationId(), student.getId(), ids).stream()
                .collect(Collectors.toMap(CustomFieldValue::getCustomFieldId, Function.identity()));
        var result = new ArrayList<Answer>();
        for (var field : definitions) {
            var row = existing.get(field.getId());
            if (input.containsKey(field.getCode())) {
                row = apply(student, field, row, input.get(field.getCode()), data, changes);
            }
            result.add(display(field, row));
        }
        return result;
    }

    private CustomFieldValue apply(Student student, CustomField field, CustomFieldValue row, Object input,
                                   Data data, List<Change> changes) {
        String previous = row == null ? null : row.getFieldValue();
        String value = CustomFieldRules.answer(field, input, previous);
        boolean isClearingDefault = row == null && value == null && field.getDefaultValue() != null;
        if (!isClearingDefault && Objects.equals(previous, value)) return row;
        if (value != null && data instanceof Health health && !Boolean.TRUE.equals(health.emergencyTreatmentConsent())) {
            throw new BadRequestException("Guardian consent is required to record health details.");
        }
        if (row == null) row = mapper.newValue(student.getOrganizationId(), student.getId(), field.getId());
        row.setFieldValue(value);
        if (row.getId() == null) values.save(row);
        String prefix = field.isSensitive() ? "custom.private." : "custom.";
        changes.add(new Change(prefix + field.getCode(), previous, value));
        return row;
    }

    /** A suggestion is not a saved answer. An explicit clear suppresses it on later reads. */
    private Answer display(CustomField field, CustomFieldValue row) {
        String value = row == null ? field.getDefaultValue() : row.getFieldValue();
        return mapper.answer(field, value, row == null && value != null);
    }
}
