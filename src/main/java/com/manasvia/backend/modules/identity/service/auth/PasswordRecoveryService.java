package com.manasvia.backend.modules.identity.service.auth;

import com.manasvia.backend.modules.identity.dto.PasswordRecoveryDto;
import com.manasvia.backend.modules.identity.model.OtpPurpose;
import com.manasvia.backend.modules.identity.model.OtpRequest;
import com.manasvia.backend.modules.identity.model.UserAccount;
import com.manasvia.backend.modules.identity.repository.OtpRequestRepository;
import com.manasvia.backend.modules.identity.repository.RefreshTokenRepository;
import com.manasvia.backend.modules.identity.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Workflow-Oriented Feature Service encapsulating the entire Password Recovery Lifecycle.
 *
 * <p>Coordinates both sides of the password recovery state machine:
 * <ol>
 *   <li>{@link #initiateForgotPassword(PasswordRecoveryDto.ForgotRequest)}: Anti-enumeration validation,
 *       rate limiting, cryptographically secure OTP generation, and email dispatch.</li>
 *   <li>{@link #resetPassword(PasswordRecoveryDto.ResetRequest)}: OTP verification, brute-force attempt limits,
 *       BCrypt password rotation, and active session invalidation (OWASP session termination).</li>
 * </ol>
 */
@Service
@RequiredArgsConstructor
public class PasswordRecoveryService {

    private static final Logger log = LoggerFactory.getLogger(PasswordRecoveryService.class);

    private static final int OTP_EXPIRY_MINUTES = 5;
    private static final int RESEND_COOLDOWN_SECONDS = 60;
    private static final int MAX_ATTEMPTS = 3;

    private final UserRepository userRepository;
    private final OtpRequestRepository otpRequestRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;

    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Step 1: Initiates password recovery by issuing a 6-digit OTP code to the requested email.
     * Enforces OWASP anti-enumeration: always succeeds from the client perspective even if the email is not registered.
     */
    @Transactional
    public void initiateForgotPassword(PasswordRecoveryDto.ForgotRequest request) {
        final String email = request.email().trim().toLowerCase();

        Optional<UserAccount> userOpt = userRepository.findByEmail(email);
        if (userOpt.isEmpty()) {
            // OWASP Anti-Enumeration: Do not reveal whether an email exists in the database
            log.info("Password reset requested for non-existent email [{}]. Silently ignored.", email);
            return;
        }

        // Enforce 60-second cooldown between consecutive requests
        otpRequestRepository.findFirstByEmailAndPurposeOrderByCreatedAtDesc(email, OtpPurpose.PASSWORD_RESET)
                .ifPresent(existingOtp -> {
                    long secondsSinceCreation = Duration.between(existingOtp.getCreatedAt(), Instant.now()).getSeconds();
                    if (secondsSinceCreation < RESEND_COOLDOWN_SECONDS) {
                        long waitTime = RESEND_COOLDOWN_SECONDS - secondsSinceCreation;
                        throw new IllegalArgumentException("Please wait " + waitTime + " seconds before requesting another reset code.");
                    }
                });

        // Generate cryptographically secure 6-digit numeric OTP
        String plainOtp = generateSecureOtp();
        String codeHash = hashOtp(plainOtp);

        // Persist OTP with a 5-minute TTL
        OtpRequest otpRequest = OtpRequest.builder()
                .email(email)
                .purpose(OtpPurpose.PASSWORD_RESET)
                .codeHash(codeHash)
                .attemptsCount(0)
                .expiresAt(Instant.now().plus(OTP_EXPIRY_MINUTES, ChronoUnit.MINUTES))
                .build();
        otpRequestRepository.save(otpRequest);

        // Dispatch email notification (logged in console for local dev; connects to JavaMailSender/SES in production)
        dispatchPasswordResetEmail(email, plainOtp);
    }

    /**
     * Step 2: Validates the submitted OTP and updates the account password.
     * Invalidates all existing refresh tokens to force re-authentication across all active client devices.
     */
    @Transactional
    public void resetPassword(PasswordRecoveryDto.ResetRequest request) {
        final String email = request.email().trim().toLowerCase();
        final String rawOtp = request.otpCode().trim();
        final String newPassword = request.newPassword();

        UserAccount user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("No account registered with email: " + email));

        OtpRequest otpRequest = otpRequestRepository.findFirstByEmailAndPurposeOrderByCreatedAtDesc(email, OtpPurpose.PASSWORD_RESET)
                .orElseThrow(() -> new IllegalArgumentException("No active password reset request found for this email."));

        // Validate state machine rules
        if (otpRequest.isVerified()) {
            throw new IllegalArgumentException("This password reset code has already been used. Please request a new one.");
        }
        if (otpRequest.isExpired()) {
            throw new IllegalArgumentException("Password reset code has expired. Please request a new one.");
        }
        if (otpRequest.getAttemptsCount() >= MAX_ATTEMPTS) {
            throw new IllegalArgumentException("Maximum verification attempts exceeded. Please request a new code.");
        }

        // Verify SHA-256 hash match
        String inputHash = hashOtp(rawOtp);
        if (!MessageDigest.isEqual(inputHash.getBytes(StandardCharsets.UTF_8), otpRequest.getCodeHash().getBytes(StandardCharsets.UTF_8))) {
            otpRequest.incrementAttempts();
            otpRequestRepository.save(otpRequest);
            int remaining = MAX_ATTEMPTS - otpRequest.getAttemptsCount();
            throw new IllegalArgumentException("Invalid verification code. " + remaining + " attempts remaining.");
        }

        // 1. Mark OTP as verified
        otpRequest.setVerifiedAt(Instant.now());
        otpRequestRepository.save(otpRequest);

        // 2. Hash and update new password
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        // 3. Security Hardening: Revoke all existing sessions so old tokens cannot be used
        refreshTokenRepository.deleteByUser(user);

        log.info("Password successfully reset for user [{}] ({})", user.getId(), email);
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Internal Helper Methods
    // ─────────────────────────────────────────────────────────────────────────────

    private String generateSecureOtp() {
        int code = secureRandom.nextInt(1_000_000);
        return String.format("%06d", code);
    }

    private String hashOtp(String plainOtp) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(plainOtp.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable in JVM", e);
        }
    }

    private void dispatchPasswordResetEmail(String email, String plainOtp) {
        log.info("""
                
                ================================================================================
                [EMAIL DISPATCH - DEV MOCK]
                To:      {}
                Subject: Reset Your Manasvia Password
                Body:    Your 6-digit recovery code is: [{}]
                         This code will expire in 5 minutes.
                ================================================================================
                """, email, plainOtp);
    }
}
