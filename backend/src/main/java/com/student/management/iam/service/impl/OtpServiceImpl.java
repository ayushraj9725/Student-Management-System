package com.student.management.iam.service.impl;

import com.student.management.exception.BadRequestException;
import com.student.management.iam.security.entity.OtpVerification;
import com.student.management.iam.security.repository.OtpVerificationRepository;
import com.student.management.iam.service.EmailNotificationService;
import com.student.management.iam.service.OtpService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Concrete implementation for OTP generation, rate limiting, and email dispatch.
 * Decoupled from SMTP I/O through EmailNotificationService.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OtpServiceImpl implements OtpService {

    private final OtpVerificationRepository otpVerificationRepository;
    private final EmailNotificationService emailNotificationService;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.mail.reply-to:noreply@myschoolcare.com}")
    private String mailReplyTo;

    @Value("${app.mail.frontend-url:http://localhost:4000}")
    private String frontendBaseUrl;

    private static final int MAX_ATTEMPTS = 3;

    @Override
    @Transactional
    public String generateAndSendOtp(String email, String purpose) {
        String cleanEmail = email != null ? email.trim().toLowerCase() : "";
        log.info("Generating OTP for email: {} with purpose: {}", cleanEmail, purpose);

        // Invalidate previous unverified OTPs for this email and purpose
        otpVerificationRepository.deleteAllByEmailIgnoreCase(cleanEmail);

        // Generate 6-digit cryptographic random code (100000 - 999999)
        int codeInt = 100000 + secureRandom.nextInt(900000);
        String otpCode = String.valueOf(codeInt);

        int validityMinutes = ("ONBOARDING_SETUP".equalsIgnoreCase(purpose)
                || "STAFF_INVITE".equalsIgnoreCase(purpose)) ? 15 : 5;

        OtpVerification verification = OtpVerification.builder()
                .email(cleanEmail)
                .otpCode(otpCode)
                .purpose(purpose)
                .expiresAt(Instant.now().plus(validityMinutes, ChronoUnit.MINUTES))
                .attemptCount(0)
                .isVerified(false)
                .build();

        otpVerificationRepository.save(verification);

        // Dispatch Email
        sendOtpEmail(cleanEmail, otpCode, purpose);

        return otpCode;
    }

    @Override
    @Transactional
    public boolean verifyOtp(String email, String otpCode, String purpose) {
        String cleanEmail = email != null ? email.trim().toLowerCase() : "";
        String cleanOtp = otpCode != null ? otpCode.replaceAll("\\s+", "").trim() : "";
        log.info("Verifying OTP for email: {} with purpose: {}", cleanEmail, purpose);

        OtpVerification verification = otpVerificationRepository
                .findTopByEmailIgnoreCaseAndPurposeAndIsVerifiedFalseOrderByIdDesc(cleanEmail, purpose)
                .or(() -> otpVerificationRepository.findTopByEmailIgnoreCaseAndIsVerifiedFalseOrderByIdDesc(cleanEmail))
                .orElseThrow(() -> new BadRequestException("No active OTP request found for this email (" + cleanEmail + "). Please request a new code."));

        if (verification.isExpired()) {
            throw new BadRequestException("OTP has expired. Please request a new one.");
        }

        int currentAttempts = verification.getAttemptCount() != null ? verification.getAttemptCount() + 1 : 1;
        verification.setAttemptCount(currentAttempts);

        if (currentAttempts > MAX_ATTEMPTS) {
            otpVerificationRepository.delete(verification);
            throw new BadRequestException("Maximum verification attempts exceeded. Please request a new OTP.");
        }

        if (!verification.getOtpCode().equals(cleanOtp)) {
            otpVerificationRepository.save(verification);
            throw new BadRequestException("Invalid OTP code. " + (MAX_ATTEMPTS - currentAttempts) + " attempts remaining.");
        }

        verification.setIsVerified(true);
        otpVerificationRepository.save(verification);
        log.info("OTP successfully verified for email: {}", cleanEmail);
        return true;
    }

    private void sendOtpEmail(String toEmail, String code, String purpose) {
        boolean isSchoolOnboarding = "ONBOARDING_SETUP".equalsIgnoreCase(purpose);
        boolean isStaffInvite = "STAFF_INVITE".equalsIgnoreCase(purpose);
        boolean isSetupFlow = isSchoolOnboarding || isStaffInvite;

        String setupUrl = frontendBaseUrl + "/setup-password?email=" + toEmail;
        String validityText = isSetupFlow ? "15 minutes" : "5 minutes";

        String subject;
        String introLine;
        if (isSchoolOnboarding) {
            subject = "Set up your administrator password - My School Care";
            introLine = "Your school account has been created on My School Care. Use the link and verification code below to set up your password and activate your account.";
        } else if (isStaffInvite) {
            subject = "You are invited to join My School Care";
            introLine = "Your school administrator has created an account for you on My School Care. Use the link and verification code below to set up your password and sign in.";
        } else {
            subject = "Password reset verification code - My School Care";
            introLine = "A password reset was requested for your My School Care account. Use the verification code below to continue.";
        }

        StringBuilder plain = new StringBuilder();
        plain.append("Hello,\n\n").append(introLine).append("\n\n");
        if (isSetupFlow) {
            plain.append("Setup Link: ").append(setupUrl).append("\n");
        }
        plain.append("Verification Code (OTP): ").append(code).append("\n");
        plain.append("Valid For: ").append(validityText).append("\n\n");
        plain.append("If you did not expect this email, you can safely ignore it.\n\n");
        plain.append("Regards,\nMy School Care");

        String htmlContent = buildSimpleHtmlEmail(introLine, code, validityText, isSetupFlow ? setupUrl : null);

        // Non-blocking asynchronous email dispatch decoupled from DB transaction
        emailNotificationService.sendEmailAsync(toEmail, subject, plain.toString(), htmlContent);
    }

    private String buildSimpleHtmlEmail(String introLine, String code, String validityText, String setupUrl) {
        String linkSection = setupUrl != null
                ? "<p style='margin: 12px 0;'><strong>Setup Link:</strong> <a href='" + setupUrl + "' style='color: #172b4d;'>" + setupUrl + "</a></p>"
                : "";

        return "<!DOCTYPE html>"
                + "<html><head><meta charset='UTF-8'></head>"
                + "<body style='margin:0; padding:24px; font-family: Arial, sans-serif; color:#1e293b; background-color:#ffffff; font-size:14px; line-height:1.6;'>"
                + "<div style='max-width:520px;'>"
                + "<p style='margin:0 0 12px 0;'>Hello,</p>"
                + "<p style='margin:0 0 14px 0;'>" + introLine + "</p>"
                + linkSection
                + "<p style='margin: 12px 0;'><strong>Verification Code (OTP):</strong> <span style='font-family: Consolas, monospace; font-size:18px; font-weight:700; letter-spacing:2px; color:#172b4d;'>" + code + "</span></p>"
                + "<p style='margin: 0 0 16px 0; color:#475569; font-size:13px;'>This code is valid for <strong>" + validityText + "</strong>. Do not share it with anyone.</p>"
                + "<p style='margin: 0 0 16px 0; color:#64748b; font-size:13px;'>If you did not expect this email, you can safely ignore it.</p>"
                + "<p style='margin: 0; color:#334155;'>Regards,<br/>My School Care</p>"
                + "</div>"
                + "</body></html>";
    }
}
