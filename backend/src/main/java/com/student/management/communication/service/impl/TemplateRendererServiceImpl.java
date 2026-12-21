package com.student.management.communication.service.impl;

import com.student.management.communication.dto.RenderedMessage;
import com.student.management.communication.service.TemplateRendererService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
public class TemplateRendererServiceImpl implements TemplateRendererService {
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{\\s*([A-Za-z][A-Za-z0-9_]{0,39})\\s*}}");
    private static final int MAX_URL_LENGTH = 500;

    @Override
    public Set<String> unknownPlaceholders(String template) {
        Set<String> unknown = new LinkedHashSet<>();
        if (template == null) return unknown;
        Matcher matcher = PLACEHOLDER.matcher(template);
        while (matcher.find()) {
            if (!ALLOWED_VARIABLES.contains(matcher.group(1))) unknown.add(matcher.group(1));
        }
        return unknown;
    }

    @Override
    public String renderInApp(String template, Map<String, String> variables) {
        return render(template, variables, UnaryOperator.identity());
    }

    @Override
    public RenderedMessage renderEmail(String subjectTemplate, String bodyTemplate, Map<String, String> variables) {
        String subject = render(subjectTemplate, variables, UnaryOperator.identity())
                .replaceAll("[\\r\\n]+", " ").trim();
        String plain = render(bodyTemplate, variables, UnaryOperator.identity());
        String body = render(bodyTemplate, variables, text -> HtmlUtils.htmlEscape(text, "UTF-8"))
                .replace("\r\n", "\n").replace("\r", "\n").replace("\n", "<br>");
        return new RenderedMessage(subject, plain, "<div>" + body + "</div>");
    }

    private String render(String template, Map<String, String> variables, UnaryOperator<String> escaper) {
        if (template == null || template.isEmpty()) return "";
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder out = new StringBuilder();
        int last = 0;
        while (matcher.find()) {
            out.append(escaper.apply(template.substring(last, matcher.start())));
            out.append(escaper.apply(valueOf(matcher.group(1), variables)));
            last = matcher.end();
        }
        return out.append(escaper.apply(template.substring(last))).toString();
    }

    private String valueOf(String name, Map<String, String> variables) {
        if (!ALLOWED_VARIABLES.contains(name)) {
            log.warn("operation=template_render outcome=unknown_placeholder name={}", name);
            return "";
        }
        String value = variables == null ? null : variables.get(name);
        if (value == null) return "";
        return "actionUrl".equals(name) ? safeUrl(value) : value;
    }

    private String safeUrl(String candidate) {
        String url = candidate.trim();
        if (url.isEmpty() || url.length() > MAX_URL_LENGTH
                || url.chars().anyMatch(c -> c <= 0x20 || c == 0x7f || c == '\\')) {
            return "";
        }
        String lower = url.toLowerCase(Locale.ROOT);
        boolean relative = url.startsWith("/") && !url.startsWith("//");
        boolean web = (lower.startsWith("http://") && lower.length() > 7)
                || (lower.startsWith("https://") && lower.length() > 8);
        return relative || web ? url : "";
    }
}
