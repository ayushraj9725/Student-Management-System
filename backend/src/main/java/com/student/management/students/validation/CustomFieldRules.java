package com.student.management.students.validation;

import com.student.management.exception.BadRequestException;
import com.student.management.students.dto.request.CustomFieldRequest;
import com.student.management.students.entity.CustomField;
import com.student.management.students.security.SensitiveValueMasker;

import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

public final class CustomFieldRules {
    private CustomFieldRules() {}

    public static boolean isSensitive(CustomFieldRequest input) {
        return input.sensitive() || "HEALTH".equals(input.section());
    }

    public static void validate(CustomFieldRequest input) {
        List<String> options = input.options() == null ? List.of() : input.options();
        boolean hasChoices = !options.isEmpty();
        if ("DROPDOWN".equals(input.dataType()) != hasChoices) {
            throw new BadRequestException("Supply choices for dropdown fields only.");
        }
        if (options.stream().map(option -> option.strip().toLowerCase(Locale.ROOT)).distinct().count() != options.size()) {
            throw new BadRequestException("Dropdown choices must be unique.");
        }
        if (options.stream().anyMatch(option -> !option.equals(option.strip()) || option.startsWith(SensitiveValueMasker.HIDDEN))) {
            throw new BadRequestException("Invalid dropdown choice.");
        }
        if (input.defaultValue() != null) {
            if (isSensitive(input)) {
                throw new BadRequestException("Sensitive and Health fields cannot have shared defaults.");
            }
            validateValue(input.dataType(), options, input.defaultValue().strip());
        }
    }

    public static List<String> choices(String options) {
        return options == null ? List.of() : options.lines().toList();
    }

    public static String answer(CustomField field, Object input, String previous) {
        if (input == null) return null;
        if (!(input instanceof String) && !(input instanceof Number && "NUMBER".equals(field.getDataType()))) {
            throw new BadRequestException("Invalid custom field type.");
        }
        String value = input.toString().strip();
        if (value.isEmpty()) return null;
        if (field.isSensitive() && previous != null && SensitiveValueMasker.HIDDEN.equals(value)) return previous;
        validateValue(field.getDataType(), choices(field.getOptions()), value);
        return value;
    }

    private static void validateValue(String type, List<String> choices, String value) {
        if (value.isBlank() || value.length() > 2000 || value.indexOf(0) >= 0 || value.startsWith(SensitiveValueMasker.HIDDEN)) {
            throw new BadRequestException("Invalid custom field value.");
        }
        boolean isValid = switch (type) {
            case "TEXT" -> true;
            case "NUMBER" -> value.matches("[+-]?[0-9]+(\\.[0-9]+)?");
            case "DATE" -> isDate(value);
            case "DROPDOWN" -> choices.contains(value);
            default -> false;
        };
        if (!isValid) throw new BadRequestException("Value does not match the custom field type or choices.");
    }

    private static boolean isDate(String value) {
        if (!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}") || value.startsWith("0000")) return false;
        try {
            DateTimeFormatter.ISO_LOCAL_DATE.parse(value);
            return true;
        } catch (DateTimeParseException invalid) {
            return false;
        }
    }
}
