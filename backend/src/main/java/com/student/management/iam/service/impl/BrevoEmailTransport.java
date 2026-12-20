package com.student.management.iam.service.impl;

import com.student.management.iam.service.EmailTransport;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * HTTPS (port 443) email transport using Brevo Transactional Email API.
 * Designed for cloud platforms (such as Render Free Tier) where outbound SMTP ports are blocked.
 * Can be disabled or removed cleanly via MAIL_PROVIDER=smtp with zero caller changes.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.mail.provider", havingValue = "brevo")
public class BrevoEmailTransport implements EmailTransport {

    private static final String BREVO_API_URL = "https://api.brevo.com/v3/smtp/email";

    private final HttpClient httpClient;

    @Value("${app.mail.brevo.api-key:}")
    private String apiKey;

    @Value("${app.mail.sender-email:${spring.mail.username:ayushrajtech01@gmail.com}}")
    private String senderEmail;

    @Value("${app.mail.from-name:My School Care}")
    private String mailFromName;

    @Value("${app.mail.reply-to:noreply@myschoolcare.com}")
    private String mailReplyTo;

    public BrevoEmailTransport() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public BrevoEmailTransport(HttpClient httpClient, String apiKey, String senderEmail, String mailFromName, String mailReplyTo) {
        this.httpClient = httpClient;
        this.apiKey = apiKey;
        this.senderEmail = senderEmail;
        this.mailFromName = mailFromName;
        this.mailReplyTo = mailReplyTo;
    }

    @Override
    public boolean send(String toEmail, String subject, String plainText, String htmlContent) throws Exception {
        return send(toEmail, subject, plainText, htmlContent, null);
    }

    @Override
    public boolean send(String toEmail, String subject, String plainText, String htmlContent, String replyTo) throws Exception {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("MAIL_PROVIDER=brevo is active, but BREVO_API_KEY is empty.");
            return false;
        }

        String jsonBody = buildJsonPayload(toEmail, subject, plainText, htmlContent, replyTo);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BREVO_API_URL))
                .timeout(Duration.ofSeconds(15))
                .header("accept", "application/json")
                .header("content-type", "application/json")
                .header("api-key", apiKey.trim())
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 200 && response.statusCode() < 300) {
            log.info("operation=brevo_send outcome=sent status={}", response.statusCode());
            return true;
        }

        throw new IllegalStateException("Brevo API returned HTTP " + response.statusCode() + ": " + response.body());
    }

    private String buildJsonPayload(String toEmail, String subject, String plainText, String htmlContent, String replyTo) {
        boolean custom = replyTo != null && !replyTo.isBlank();
        StringBuilder sb = new StringBuilder();
        sb.append("{\"sender\":{\"name\":").append(jsonStr(mailFromName))
          .append(",\"email\":").append(jsonStr(senderEmail)).append("},");
        sb.append("\"to\":[{\"email\":").append(jsonStr(toEmail)).append("}],");
        sb.append("\"replyTo\":{");
        if (!custom) sb.append("\"name\":").append(jsonStr(mailFromName + " No-Reply")).append(",");
        sb.append("\"email\":").append(jsonStr(custom ? replyTo.trim() : mailReplyTo)).append("},");
        sb.append("\"subject\":").append(jsonStr(subject));
        if (htmlContent != null && !htmlContent.isBlank()) {
            sb.append(",\"htmlContent\":").append(jsonStr(htmlContent));
        }
        if (plainText != null && !plainText.isBlank()) {
            sb.append(",\"textContent\":").append(jsonStr(plainText));
        }
        sb.append("}");
        return sb.toString();
    }

    private static String jsonStr(String value) {
        if (value == null) return "null";
        StringBuilder out = new StringBuilder(value.length() + 16);
        out.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        out.append('"');
        return out.toString();
    }
}
