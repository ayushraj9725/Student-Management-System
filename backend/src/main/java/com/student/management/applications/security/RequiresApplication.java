package com.student.management.applications.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a controller or handler method as requiring an active tenant entitlement
 * for the specified ApplicationModule code (e.g., "STUDENT_MANAGEMENT", "ATTENDANCE").
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiresApplication {
    String value();
}
