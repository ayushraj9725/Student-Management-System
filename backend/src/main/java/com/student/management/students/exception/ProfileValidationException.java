package com.student.management.students.exception;

import com.student.management.exception.BadRequestException;

/** Stable diagnostic code independent of the message shown to the school. */
public final class ProfileValidationException extends BadRequestException {
    private final String code;

    public ProfileValidationException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() { return code; }
}
