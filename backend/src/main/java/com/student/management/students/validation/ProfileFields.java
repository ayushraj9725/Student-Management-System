package com.student.management.students.validation;

import com.student.management.exception.BadRequestException;
import com.student.management.students.dto.request.Patch;
import com.student.management.students.util.PhoneNumbers;
import com.student.management.students.security.SensitiveValueMasker;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;

/** Explicit section fields only. Omission keeps a value, explicit null clears it, and masked input never replaces it. */
public final class ProfileFields {
    public record Change(String fieldCode, String before, String after) {}
    private static final Set<String> IDENTIFIERS = Set.of("governmentId", "apaar", "pen");
    private static final Set<String> PRIVATE = Set.of("religion", "socialCategory", "minorityStatus", "bloodGroup",
            "specialNeeds", "specialNeedsType", "annualIncome", "custodyNote", "learningSupportNote");
    private final String prefix;
    private final List<Change> changes;

    public ProfileFields(String prefix, List<Change> changes) {
        this.prefix = prefix;
        this.changes = changes;
    }

    public static String mask(String code, String value) {
        if (code.startsWith("health.") || code.startsWith("custom.private.")) return SensitiveValueMasker.maskText(value);
        if (code.startsWith("custom.")) return value;
        String key = code.substring(code.lastIndexOf('.') + 1);
        if (IDENTIFIERS.contains(key)) return SensitiveValueMasker.maskIdentifier(value);
        return PRIVATE.contains(key) ? SensitiveValueMasker.maskText(value) : value;
    }

    public void text(String key, Patch<String> patch, String old, Consumer<String> setter, int max) {
        text(key, patch, old, setter, max, Function.identity());
    }

    /** Keep unchanged legacy text; new list entries use the canonical code. */
    public void lookup(String key, Patch<String> patch, String old, Consumer<String> setter) {
        if (patch == null || Objects.equals(patch.value(), old)) return;
        text(key, patch, old, setter, 40, value -> value.toUpperCase(Locale.ROOT));
    }

    /** Only the exact mask returned for the existing value can be echoed as a no-op. */
    void text(String key, Patch<String> patch, String old, Consumer<String> setter, int max, Function<String, String> normalize) {
        if (patch == null) return;
        String input = patch.value() == null ? null : patch.value().strip();
        if (input != null && input.isEmpty()) input = null;
        if (input != null && (input.length() > max || input.indexOf(0) >= 0)) throw invalid(key);
        if (input != null && input.startsWith(SensitiveValueMasker.HIDDEN)
                && (prefix.equals("health") || PRIVATE.contains(key) || IDENTIFIERS.contains(key))) {
            if (!input.equals(mask(prefix + "." + key, old))) throw invalid(key);
            return;
        }
        change(key, old, input == null ? null : normalize.apply(input), setter);
    }

    public void choice(String key, Patch<String> patch, String old, Consumer<String> setter, String... choices) {
        text(key, patch, old, setter, 30, value -> {
            if (!Arrays.asList(choices).contains(value)) throw invalid(key);
            return value;
        });
    }

    public void phone(String key, Patch<String> patch, String old, Consumer<String> setter) {
        text(key, patch, old, setter, 20, value -> {
            String number = PhoneNumbers.normalize(value);
            if (number == null || !number.matches("\\+?[0-9]{7,19}")) throw invalid(key);
            return number;
        });
    }

    public void email(String key, Patch<String> patch, String old, Consumer<String> setter) {
        text(key, patch, old, setter, 150, value -> {
            if (!value.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) throw invalid(key);
            return value;
        });
    }

    public void flag(String key, Patch<Boolean> patch, Boolean old, Consumer<Boolean> setter, boolean nullable) {
        if (patch == null) return;
        if (!nullable && patch.value() == null) throw invalid(key);
        change(key, old, patch.value(), setter);
    }

    void date(String key, Patch<LocalDate> patch, LocalDate old, Consumer<LocalDate> setter) {
        if (patch == null) return;
        LocalDate value = patch.value();
        if (value != null && (value.getYear() < 1 || value.isAfter(LocalDate.now()))) throw invalid(key);
        change(key, old, value, setter);
    }

    void coordinate(String key, Patch<BigDecimal> patch, BigDecimal old, Consumer<BigDecimal> setter, int bound) {
        if (patch == null) return;
        BigDecimal value = patch.value();
        if (value != null && value.abs().compareTo(BigDecimal.valueOf(bound)) > 0) throw invalid(key);
        try {
            change(key, old, value == null ? null : value.setScale(6), setter);
        } catch (ArithmeticException ex) {
            throw invalid(key);
        }
    }

    public void removed(String key, Object old) {
        if (old != null) changes.add(new Change(prefix + "." + key, old.toString(), null));
    }

    private <T> void change(String key, T old, T value, Consumer<T> setter) {
        if (Objects.equals(old, value)) return;
        setter.accept(value);
        changes.add(new Change(prefix + "." + key, Objects.toString(old, null), Objects.toString(value, null)));
    }

    private BadRequestException invalid(String key) {
        return new BadRequestException("Invalid value for " + prefix + "." + key + ".");
    }
}
