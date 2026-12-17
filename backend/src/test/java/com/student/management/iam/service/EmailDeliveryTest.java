package com.student.management.iam.service;

import com.student.management.iam.security.repository.OtpVerificationRepository;
import com.student.management.iam.service.impl.BrevoEmailTransport;
import com.student.management.iam.service.impl.EmailNotificationServiceImpl;
import com.student.management.iam.service.impl.OtpServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailDeliveryTest {

    @Mock
    private HttpClient httpClient;

    @Mock
    private HttpResponse<String> httpResponse;

    @Mock
    private EmailTransport emailTransport;

    @Mock
    private OtpVerificationRepository otpVerificationRepository;

    @Mock
    private EmailNotificationService emailNotificationService;

    @Test
    @DisplayName("BrevoEmailTransport returns false when BREVO_API_KEY is missing")
    void brevoTransportReturnsFalseWithoutApiKey() throws Exception {
        BrevoEmailTransport transport = new BrevoEmailTransport(
                httpClient, "", "ayushrajtech01@gmail.com", "My School Care", "noreply@myschoolcare.com");

        boolean sent = transport.send("user@school.edu", "Test Subject", "Plain", "<p>Hi</p>");

        assertFalse(sent);
        verifyNoInteractions(httpClient);
    }

    @Test
    @DisplayName("BrevoEmailTransport sends HTTPS POST with api-key header and returns true on 201")
    @SuppressWarnings("unchecked")
    void brevoTransportSendsHttpsPostOn201() throws Exception {
        when(httpResponse.statusCode()).thenReturn(201);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(httpResponse);

        BrevoEmailTransport transport = new BrevoEmailTransport(
                httpClient, "xkeysib-test-123", "ayushrajtech01@gmail.com", "My School Care", "noreply@myschoolcare.com");

        boolean sent = transport.send("teacher@school.edu", "OTP Code", "Your code is 123456", "<b>123456</b>");

        assertTrue(sent);
        ArgumentCaptor<HttpRequest> reqCaptor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient, times(1)).send(reqCaptor.capture(), any());
        assertEquals("https://api.brevo.com/v3/smtp/email", reqCaptor.getValue().uri().toString());
        assertEquals("xkeysib-test-123", reqCaptor.getValue().headers().firstValue("api-key").orElse(""));
    }

    @Test
    @DisplayName("BrevoEmailTransport throws IllegalStateException when Brevo API returns 401")
    @SuppressWarnings("unchecked")
    void brevoTransportThrowsOnNon2xx() throws Exception {
        when(httpResponse.statusCode()).thenReturn(401);
        when(httpResponse.body()).thenReturn("{\"message\":\"unauthorized\"}");
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(httpResponse);

        BrevoEmailTransport transport = new BrevoEmailTransport(
                httpClient, "bad-key", "ayushrajtech01@gmail.com", "My School Care", "noreply@myschoolcare.com");

        assertThrows(IllegalStateException.class, () ->
                transport.send("teacher@school.edu", "OTP Code", "Plain", "<p>Hi</p>"));
    }

    @Test
    @DisplayName("EmailNotificationServiceImpl delegates to transport and falls back cleanly on exception")
    void notificationServiceDelegatesAndFallsBackCleanly() throws Exception {
        EmailNotificationServiceImpl service = new EmailNotificationServiceImpl();
        ReflectionTestUtils.setField(service, "emailTransport", emailTransport);
        ReflectionTestUtils.setField(service, "mailUsername", "ayushrajtech01@gmail.com");
        ReflectionTestUtils.setField(service, "mailFromName", "My School Care");
        ReflectionTestUtils.setField(service, "mailReplyTo", "noreply@myschoolcare.com");

        when(emailTransport.send(anyString(), anyString(), anyString(), anyString()))
                .thenThrow(new RuntimeException("Simulated network error"));

        CompletableFuture<Boolean> future = service.sendEmailAsync("staff@school.edu", "Subject", "Plain", "<p>Hi</p>");
        assertTrue(future.get());
        verify(emailTransport, times(1)).send("staff@school.edu", "Subject", "Plain", "<p>Hi</p>");
    }

    @Test
    @DisplayName("OtpServiceImpl sends simple, jargon-free templates for ONBOARDING_SETUP, STAFF_INVITE, and PASSWORD_RESET")
    void otpServiceSendsSimplePurposeSeparatedTemplates() {
        OtpServiceImpl otpService = new OtpServiceImpl(otpVerificationRepository, emailNotificationService);
        ReflectionTestUtils.setField(otpService, "frontendBaseUrl", "https://myschoolcare-dev.vercel.app");

        // 1. School Onboarding
        otpService.generateAndSendOtp("principal@school.edu", "ONBOARDING_SETUP");
        ArgumentCaptor<String> subjectCap = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> plainCap = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> htmlCap = ArgumentCaptor.forClass(String.class);
        verify(emailNotificationService).sendEmailAsync(eq("principal@school.edu"), subjectCap.capture(), plainCap.capture(), htmlCap.capture());
        assertEquals("Set up your administrator password - My School Care", subjectCap.getValue());
        assertTrue(plainCap.getValue().contains("https://myschoolcare-dev.vercel.app/setup-password?email=principal@school.edu"));
        assertTrue(plainCap.getValue().contains("15 minutes"));
        assertFalse(htmlCap.getValue().toLowerCase().contains("tenant"));

        // 2. Staff Invite
        otpService.generateAndSendOtp("teacher@school.edu", "STAFF_INVITE");
        verify(emailNotificationService).sendEmailAsync(eq("teacher@school.edu"), subjectCap.capture(), plainCap.capture(), htmlCap.capture());
        assertEquals("You are invited to join My School Care", subjectCap.getValue());
        assertTrue(plainCap.getValue().contains("https://myschoolcare-dev.vercel.app/setup-password?email=teacher@school.edu"));
        assertTrue(plainCap.getValue().contains("15 minutes"));

        // 3. Password Reset
        otpService.generateAndSendOtp("user@school.edu", "PASSWORD_RESET");
        verify(emailNotificationService).sendEmailAsync(eq("user@school.edu"), subjectCap.capture(), plainCap.capture(), htmlCap.capture());
        assertEquals("Password reset verification code - My School Care", subjectCap.getValue());
        assertTrue(plainCap.getValue().contains("5 minutes"));
        assertFalse(plainCap.getValue().contains("/setup-password"));
    }
}
