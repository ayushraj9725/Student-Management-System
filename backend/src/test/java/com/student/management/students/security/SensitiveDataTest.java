package com.student.management.students.security;

import com.student.management.students.crypto.SensitiveTextConverter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SensitiveDataTest {

    @Test
    void identifierKeepsOnlyLastFourCharacters() {
        assertEquals("********9012", SensitiveValueMasker.maskIdentifier("1234 5678 9012".replace(" ", "")));
        assertEquals("********1234", SensitiveValueMasker.maskIdentifier("  ABCD1234  "));
    }

    @Test
    void shortOrEmptyIdentifierIsHandledSafely() {
        assertEquals("********", SensitiveValueMasker.maskIdentifier("1234"));
        assertEquals("********", SensitiveValueMasker.maskIdentifier("12"));
        assertNull(SensitiveValueMasker.maskIdentifier(null));
        assertEquals("", SensitiveValueMasker.maskIdentifier(""));
        assertEquals(" ", SensitiveValueMasker.maskIdentifier(" "));
    }

    @Test
    void freeTextIsFullyHiddenAndDoesNotRevealLength() {
        assertEquals(SensitiveValueMasker.HIDDEN, SensitiveValueMasker.maskText("Peanut allergy, carries an EpiPen"));
        assertEquals(SensitiveValueMasker.HIDDEN, SensitiveValueMasker.maskText("x"));
        assertFalse(SensitiveValueMasker.maskText("allergy").contains("allergy"));
        assertNull(SensitiveValueMasker.maskText(null));
    }

    @Test
    void converterPassesValuesThroughUntilEncryptionIsSwitchedOn() {
        SensitiveTextConverter converter = new SensitiveTextConverter();
        assertEquals("Peanuts", converter.convertToDatabaseColumn("Peanuts"));
        assertEquals("Peanuts", converter.convertToEntityAttribute("Peanuts"));
        assertNull(converter.convertToDatabaseColumn(null));
        assertNull(converter.convertToEntityAttribute(null));
        String hindi = "\u092E\u0942\u0902\u0917\u092B\u0932\u0940";
        assertEquals(hindi, converter.convertToEntityAttribute(converter.convertToDatabaseColumn(hindi)));
    }
}
