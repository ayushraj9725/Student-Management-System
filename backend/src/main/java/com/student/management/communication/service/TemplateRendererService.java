package com.student.management.communication.service;

import com.student.management.communication.dto.RenderedMessage;

import java.util.Map;
import java.util.Set;

/**
 * Renders {{placeholder}} templates. Only allowlisted variables are substituted; unknown
 * placeholders render empty. Values are never re-expanded and never executed.
 */
public interface TemplateRendererService {
    Set<String> ALLOWED_VARIABLES = Set.of("schoolName", "recipientName", "title", "message", "actionUrl");

    /** Placeholder names in the template that are not allowed variables (used to reject bad templates when saving). */
    Set<String> unknownPlaceholders(String template);

    /** Plain-text rendering for the in-app inbox (no HTML escaping; the UI renders text safely). */
    String renderInApp(String template, Map<String, String> variables);

    /** Email rendering: header-safe subject, plain-text body and fully HTML-escaped HTML body. */
    RenderedMessage renderEmail(String subjectTemplate, String bodyTemplate, Map<String, String> variables);
}
