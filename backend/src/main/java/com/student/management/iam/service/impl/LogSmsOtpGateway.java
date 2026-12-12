package com.student.management.iam.service.impl;

import com.student.management.iam.service.SmsOtpGateway;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Default log-backed SMS OTP gateway for local/dev testing before live SMS provider integration.
 */
@Slf4j
@Component
public class LogSmsOtpGateway implements SmsOtpGateway {

    @Override
    public void sendOtp(String phoneNumber, String otpCode, String purpose) {
        log.info("[SMS OTP DEV GATEWAY] Purpose={} | Phone={} | OTP={}", purpose, phoneNumber, otpCode);
    }
}
