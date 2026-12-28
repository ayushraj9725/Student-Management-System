package com.student.management.students.report;

import com.student.management.students.security.SensitiveValueMasker;
import com.student.management.students.security.StudentSection;

import java.math.BigDecimal;
import java.util.function.BiConsumer;

public final class PrintableProfile {
    private final StringBuilder body = new StringBuilder();
    private final boolean reveal;
    private final BiConsumer<String, String> audit;
    private StudentSection section;

    public PrintableProfile(String name, boolean card, boolean reveal, BiConsumer<String, String> audit) {
        this.reveal = reveal;
        this.audit = audit;
        body.append("<h1>").append(card ? "Emergency card" : "Student profile").append("</h1>");
        field("Name", name);
    }

    public void section(StudentSection next, boolean card) {
        section = next;
        if (!card) heading(switch (next) {
            case PERSONAL -> "Personal";
            case ADDRESS -> "Address";
            case PARENTS -> "Parents & guardians";
            case PREVIOUS -> "Previous institution";
            case DOCUMENTS -> "Documents";
            case CUSTOM -> "Custom";
            case HEALTH -> "Health";
        });
    }

    public void heading(String label) {
        body.append("<h2>").append(escape(label)).append("</h2>");
    }

    public void photo(byte[] bytes) {
        if (bytes == null) return;
        if (reveal) audit.accept(section.code(), "photo");
        body.append("<img alt=\"Student photo\" src=\"data:image/png;base64,")
                .append(ReportRenderer.thumbnail(bytes)).append("\" />");
    }

    public void field(String label, Object value) {
        if (value == null || value.toString().isBlank()) return;
        body.append("<p><b>").append(escape(label)).append(": </b>").append(escape(display(value))).append("</p>");
    }

    public void sensitive(String label, String code, Object value) {
        if (value == null || value.toString().isBlank()) return;
        if (reveal) {
            audit.accept(section.code(), code);
            field(label, value);
        } else {
            boolean identifier = code.equals("pen") || code.equals("apaar") || code.equals("governmentId")
                    || code.endsWith(".governmentId");
            field(label, identifier ? SensitiveValueMasker.maskIdentifier(display(value)) : SensitiveValueMasker.HIDDEN);
        }
    }

    private static String display(Object value) {
        return switch (value) {
            case Boolean flag -> flag ? "Yes" : "No";
            case BigDecimal decimal -> decimal.toPlainString();
            default -> value.toString();
        };
    }

    private static String escape(String value) {
        return value.replaceAll("[^\\x09\\x0A\\x0D\\x20-\\x{D7FF}\\x{E000}-\\x{FFFD}\\x{10000}-\\x{10FFFF}]", " ")
                .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    public String html() {
        return """
                <html xmlns="http://www.w3.org/1999/xhtml"><head>
                <meta charset="UTF-8" />
                <meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; img-src data:" />
                <title>Student record</title><style>
                @page { size: A4; margin: 16mm; }
                body { font-family: NotoSans, NotoDevanagari, sans-serif; color: #203044; font-size: 11pt;
                  max-width: 178mm; margin: 0 auto; padding: 10px; line-height: 1.5; word-wrap: break-word; }
                h1 { font-size: 18pt; color: #075985; margin: 0 0 8px; }
                h2 { background-color: #edf5fb; font-size: 13pt; padding: 5px; page-break-after: avoid; }
                p { margin: 0; padding: 4px; border-bottom: 1px solid #e2e8f0; white-space: pre-wrap; }
                b { color: #334155; }
                img { max-width: 32mm; max-height: 40mm; }
                </style></head><body>""" + body + "</body></html>";
    }
}
