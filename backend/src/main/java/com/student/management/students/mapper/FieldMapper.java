package com.student.management.students.mapper;

import com.student.management.students.dto.request.CustomFieldRequest;
import com.student.management.students.dto.request.LookupRequest;
import com.student.management.students.dto.response.FieldResponse.Answer;
import com.student.management.students.dto.response.FieldResponse.Choice;
import com.student.management.students.dto.response.FieldResponse.Definition;
import com.student.management.students.entity.CustomField;
import com.student.management.students.entity.CustomFieldValue;
import com.student.management.students.entity.LookupValue;
import com.student.management.students.security.SensitiveValueMasker;
import com.student.management.students.validation.CustomFieldRules;
import org.mapstruct.*;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR,
        imports = {CustomFieldRules.class, SensitiveValueMasker.class})
public interface FieldMapper {
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    CustomField newField(Long organizationId, Integer activeSlot);

    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "label", expression = "java(input.label().strip())")
    @Mapping(target = "sensitive", expression = "java(CustomFieldRules.isSensitive(input))")
    @Mapping(target = "defaultValue", expression = "java(input.defaultValue() == null ? null : input.defaultValue().strip())")
    @Mapping(target = "options", expression = "java(input.options() == null ? null : String.join(\"\\n\", input.options()))")
    void configure(@MappingTarget CustomField field, CustomFieldRequest input);

    @Mapping(target = "options", expression = "java(CustomFieldRules.choices(field.getOptions()))")
    Definition definition(CustomField field);

    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    CustomFieldValue newValue(Long organizationId, Long studentId, Long customFieldId);

    @Mapping(target = "value", expression = "java(field.isSensitive() ? SensitiveValueMasker.maskText(value) : value)")
    Answer answer(CustomField field, String value, boolean suggested);

    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    LookupValue newChoice(Long organizationId, String listCode);

    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "label", expression = "java(input.label().strip())")
    void configure(@MappingTarget LookupValue choice, LookupRequest input);

    @Mapping(target = "global", expression = "java(choice.getOrganizationId() == null)")
    Choice choice(LookupValue choice);
}
