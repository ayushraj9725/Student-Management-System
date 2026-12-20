package com.student.management.communication.dto;

/**
 * Fully rendered email: single-line subject, plain-text body and HTML-escaped HTML body.
 */
public record RenderedMessage(String subject, String plainText, String html) {}
