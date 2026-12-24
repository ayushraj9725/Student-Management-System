package com.student.management.students.crypto;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Single gate for every sensitive text column of the Student Directory (marked (S) in the design).
 * <p>
 * Encryption is deliberately not active yet: values pass through unchanged. All sensitive columns already
 * use this converter, so AES-256-GCM can be switched on here later without touching tables or screens.
 * When that happens, existing rows need a one-time re-encrypt.
 */
@Converter
public class SensitiveTextConverter implements AttributeConverter<String, String> {

    @Override
    public String convertToDatabaseColumn(String attribute) {
        return attribute;
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        return dbData;
    }
}
