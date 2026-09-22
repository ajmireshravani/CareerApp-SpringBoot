package com.expensetracker.expensetracker.services;

import com.expensetracker.expensetracker.models.User;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
public class OtpService {

    private static final int OTP_LENGTH = 6;
    private static final int OTP_EXPIRY_MINUTES = 5;
    private final SecureRandom random = new SecureRandom();

    public String generateOtp() {
        int bound = (int) Math.pow(10, OTP_LENGTH);
        int otp = random.nextInt(bound);
        return String.format("%0" + OTP_LENGTH + "d", otp);
    }

    public void assignOtp(User user, String otp) {
        user.setOtpCode(otp);
        user.setOtpExpiry(LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES));
    }

    public boolean isOtpValid(User user, String submittedOtp) {
        if (user.getOtpCode() == null || user.getOtpExpiry() == null) return false;
        if (LocalDateTime.now().isAfter(user.getOtpExpiry())) return false;
        return user.getOtpCode().equals(submittedOtp.trim());
    }

    public void clearOtp(User user) {
        user.setOtpCode(null);
        user.setOtpExpiry(null);
    }
}
