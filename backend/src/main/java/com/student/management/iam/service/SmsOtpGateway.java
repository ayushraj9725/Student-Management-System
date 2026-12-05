package com.student.management.iam.service;

/**
 * Abstraction for dispatching SMS OTPs (e.g., for 2FA and password reset).
 * Dev/local environments use a log-backed implementation; production plugs in an India SMS provider.
 */
public interface SmsOtpGateway {
    void sendOtp(String phoneNumber, String otpCode, String purpose);
}
