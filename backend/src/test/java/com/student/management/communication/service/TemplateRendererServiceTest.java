package com.student.management.communication.service;

import ch.qos.logback.classic.Level;
import com.student.management.communication.service.impl.TemplateRendererServiceImpl;
import com.student.management.shared.LogCapture;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TemplateRendererServiceTest {
    private static final String XSS = "<script>alert('x')</script> & \"q\"";
    private final TemplateRendererService renderer = new TemplateRendererServiceImpl();

    @Test
    void substitutesAllowedVariablesWithOrWithoutSpacesAndLeavesInAppTextUnescaped() {
        var text = renderer.renderInApp("Hi {{ recipientName }}, {{message}} @ {{schoolName}}",
                Map.of("recipientName", "Asha", "message", "A & B", "schoolName", "Delhi Public"));
        assertEquals("Hi Asha, A & B @ Delhi Public", text);
    }

    @Test
    void emailHtmlEscapesEveryValueAndLiteralTemplateText() {
        var vars = Map.of("message", XSS, "recipientName", "<b>Asha</b>", "title", XSS);
        var mail = renderer.renderEmail("[{{title}}]", "Hello {{recipientName}} <i>\n{{message}}", vars);
        assertFalse(mail.html().contains("<script>"));
        assertFalse(mail.html().contains("<b>Asha"));
        assertTrue(mail.html().contains("&lt;script&gt;"));
        assertTrue(mail.html().contains("&amp;"));
        assertTrue(mail.html().contains("&quot;q&quot;"));
        assertTrue(mail.html().contains("&lt;i&gt;<br>"));
        assertTrue(mail.plainText().contains(XSS));
    }

    @Test
    void subjectCannotInjectHeaders() {
        var mail = renderer.renderEmail("Notice {{title}}", "Body", Map.of("title", "Fee\r\nBcc: attacker@evil.example"));
        assertFalse(mail.subject().contains("\r"));
        assertFalse(mail.subject().contains("\n"));
        assertEquals("Notice Fee Bcc: attacker@evil.example", mail.subject());
    }

    @Test
    void unknownPlaceholdersRenderEmptyAndAreLoggedByNameOnly() {
        try (var logs = new LogCapture(TemplateRendererServiceImpl.class)) {
            var vars = Map.of("password", "secret-value", "message", "ok");
            assertEquals("[]ok", renderer.renderInApp("[{{password}}]{{message}}", vars));
            assertEquals("[][{{ 1bad }}]", renderer.renderInApp("[{{missing}}][{{ 1bad }}]", vars));
            assertEquals(2, logs.messages(Level.WARN).size());
            assertTrue(logs.messages(Level.WARN).getFirst().contains("name=password"));
            assertTrue(logs.list.stream().noneMatch(e -> e.getFormattedMessage().contains("secret-value")));
        }
    }

    @Test
    void valuesAreNeverExpandedAgain() {
        var vars = Map.of("title", "{{message}}", "message", "SECRET");
        assertEquals("{{message}} / SECRET", renderer.renderInApp("{{title}} / {{message}}", vars));
        assertEquals("$1 \\ $0", renderer.renderInApp("{{message}}", Map.of("message", "$1 \\ $0")));
    }

    @Test
    void missingNullAndEmptyInputsRenderSafely() {
        assertEquals("", renderer.renderInApp(null, Map.of()));
        assertEquals("", renderer.renderInApp("", null));
        assertEquals("a  b", renderer.renderInApp("a {{title}} b", null));
        var vars = new HashMap<String, String>();
        vars.put("title", null);
        assertEquals("a  b", renderer.renderInApp("a {{title}} b", vars));
        var mail = renderer.renderEmail(null, null, null);
        assertEquals("", mail.subject());
        assertEquals("<div></div>", mail.html());
    }

    @Test
    void actionUrlAllowsOnlyWebAndSiteRelativeLinks() {
        String[][] cases = {
                {"https://school.example/path?a=1&b=2", "https://school.example/path?a=1&b=2"},
                {"http://school.example", "http://school.example"},
                {"/delhi/dashboard", "/delhi/dashboard"},
                {"javascript:alert(1)", ""}, {"JaVaScRiPt:alert(1)", ""}, {"data:text/html;base64,AAA", ""},
                {"//evil.example/x", ""}, {"\\\\evil.example", ""}, {"https://a b.example", ""},
                {"https://", ""}, {"ftp://files.example", ""}, {"   ", ""}, {"/ok\nSet-Cookie: x", ""},
                {"/" + "a".repeat(600), ""}};
        for (var c : cases) {
            assertEquals(c[1], renderer.renderInApp("{{actionUrl}}", Map.of("actionUrl", c[0])), c[0]);
        }
        var mail = renderer.renderEmail("S", "<{{actionUrl}}>", Map.of("actionUrl", "https://x.example/?a=1&b=2"));
        assertTrue(mail.html().contains("https://x.example/?a=1&amp;b=2"));
    }
}
