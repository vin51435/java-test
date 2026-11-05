package com.manasvia.backend.modules.identity.service.auth;

import com.manasvia.backend.modules.identity.dto.PasswordRecoveryDto;
import com.manasvia.backend.modules.identity.model.OtpPurpose;
import com.manasvia.backend.modules.identity.model.OtpRequest;
import com.manasvia.backend.modules.identity.model.UserAccount;
import com.manasvia.backend.modules.identity.repository.OtpRequestRepository;
import com.manasvia.backend.modules.identity.repository.RefreshTokenRepository;
import com.manasvia.backend.modules.identity.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordRecoveryServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private OtpRequestRepository otpRequestRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private PasswordRecoveryService passwordRecoveryService;

    private String hash(String input) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    @DisplayName("initiateForgotPassword: Saves OTP and dispatches when user exists")
    void testInitiateForgotPasswordSuccess() {
        String email = "seeker@manasvia.com";
        UserAccount user = UserAccount.builder().id(UUID.randomUUID()).email(email).build();

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(otpRequestRepository.findFirstByEmailAndPurposeOrderByCreatedAtDesc(email, OtpPurpose.PASSWORD_RESET))
                .thenReturn(Optional.empty());

        assertThatNoException().isThrownBy(() ->
                passwordRecoveryService.initiateForgotPassword(new PasswordRecoveryDto.ForgotRequest(email))
        );

        verify(otpRequestRepository).save(any(OtpRequest.class));
    }

    @Test
    @DisplayName("initiateForgotPassword: Anti-enumeration silences unknown email without saving OTP")
    void testInitiateForgotPasswordAntiEnumeration() {
        String unknownEmail = "unknown@manasvia.com";
        when(userRepository.findByEmail(unknownEmail)).thenReturn(Optional.empty());

        assertThatNoException().isThrownBy(() ->
                passwordRecoveryService.initiateForgotPassword(new PasswordRecoveryDto.ForgotRequest(unknownEmail))
        );

        verify(otpRequestRepository, never()).save(any(OtpRequest.class));
    }

    @Test
    @DisplayName("initiateForgotPassword: Throws exception when cooldown period is still active")
    void testInitiateForgotPasswordCooldownActive() {
        String email = "seeker@manasvia.com";
        UserAccount user = UserAccount.builder().id(UUID.randomUUID()).email(email).build();

        OtpRequest recentOtp = OtpRequest.builder()
                .email(email)
                .purpose(OtpPurpose.PASSWORD_RESET)
                .createdAt(Instant.now().minus(20, ChronoUnit.SECONDS))
                .build();

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(otpRequestRepository.findFirstByEmailAndPurposeOrderByCreatedAtDesc(email, OtpPurpose.PASSWORD_RESET))
                .thenReturn(Optional.of(recentOtp));

        assertThatThrownBy(() ->
                passwordRecoveryService.initiateForgotPassword(new PasswordRecoveryDto.ForgotRequest(email))
        ).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Please wait");
    }

    @Test
    @DisplayName("resetPassword: Successfully updates password, verifies OTP, and revokes active tokens")
    void testResetPasswordSuccess() throws Exception {
        String email = "seeker@manasvia.com";
        String plainOtp = "123456";
        String newPassword = "NewSecurePassword#2026";
        String encodedPassword = "encoded_bcrypt_hash";

        UserAccount user = UserAccount.builder().id(UUID.randomUUID()).email(email).build();
        OtpRequest otp = OtpRequest.builder()
                .email(email)
                .purpose(OtpPurpose.PASSWORD_RESET)
                .codeHash(hash(plainOtp))
                .attemptsCount(0)
                .expiresAt(Instant.now().plus(5, ChronoUnit.MINUTES))
                .build();

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(otpRequestRepository.findFirstByEmailAndPurposeOrderByCreatedAtDesc(email, OtpPurpose.PASSWORD_RESET))
                .thenReturn(Optional.of(otp));
        when(passwordEncoder.encode(newPassword)).thenReturn(encodedPassword);

        PasswordRecoveryDto.ResetRequest request = new PasswordRecoveryDto.ResetRequest(email, plainOtp, newPassword);
        passwordRecoveryService.resetPassword(request);

        assertThat(otp.isVerified()).isTrue();
        assertThat(user.getPasswordHash()).isEqualTo(encodedPassword);

        verify(userRepository).save(user);
        verify(otpRequestRepository).save(otp);
        verify(refreshTokenRepository).deleteByUser(user);
    }

    @Test
    @DisplayName("resetPassword: Throws exception when code hash does not match")
    void testResetPasswordInvalidOtp() throws Exception {
        String email = "seeker@manasvia.com";
        UserAccount user = UserAccount.builder().id(UUID.randomUUID()).email(email).build();
        OtpRequest otp = OtpRequest.builder()
                .email(email)
                .purpose(OtpPurpose.PASSWORD_RESET)
                .codeHash(hash("654321"))
                .attemptsCount(0)
                .expiresAt(Instant.now().plus(5, ChronoUnit.MINUTES))
                .build();

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(otpRequestRepository.findFirstByEmailAndPurposeOrderByCreatedAtDesc(email, OtpPurpose.PASSWORD_RESET))
                .thenReturn(Optional.of(otp));

        PasswordRecoveryDto.ResetRequest request = new PasswordRecoveryDto.ResetRequest(email, "111111", "NewPassword#123");

        assertThatThrownBy(() -> passwordRecoveryService.resetPassword(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid verification code");

        assertThat(otp.getAttemptsCount()).isEqualTo(1);
        verify(otpRequestRepository).save(otp);
    }

    @Test
    @DisplayName("resetPassword: Throws exception when OTP has expired")
    void testResetPasswordExpiredOtp() throws Exception {
        String email = "seeker@manasvia.com";
        UserAccount user = UserAccount.builder().id(UUID.randomUUID()).email(email).build();
        OtpRequest otp = OtpRequest.builder()
                .email(email)
                .purpose(OtpPurpose.PASSWORD_RESET)
                .codeHash(hash("123456"))
                .expiresAt(Instant.now().minus(1, ChronoUnit.MINUTES))
                .build();

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(otpRequestRepository.findFirstByEmailAndPurposeOrderByCreatedAtDesc(email, OtpPurpose.PASSWORD_RESET))
                .thenReturn(Optional.of(otp));

        PasswordRecoveryDto.ResetRequest request = new PasswordRecoveryDto.ResetRequest(email, "123456", "NewPassword#123");

        assertThatThrownBy(() -> passwordRecoveryService.resetPassword(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Password reset code has expired");
    }

    @Test
    @DisplayName("resetPassword: Throws exception when OTP was already verified/used")
    void testResetPasswordAlreadyVerifiedOtp() throws Exception {
        String email = "seeker@manasvia.com";
        UserAccount user = UserAccount.builder().id(UUID.randomUUID()).email(email).build();
        OtpRequest otp = OtpRequest.builder()
                .email(email)
                .purpose(OtpPurpose.PASSWORD_RESET)
                .codeHash(hash("123456"))
                .verifiedAt(Instant.now().minus(10, ChronoUnit.MINUTES))
                .expiresAt(Instant.now().plus(5, ChronoUnit.MINUTES))
                .build();

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(otpRequestRepository.findFirstByEmailAndPurposeOrderByCreatedAtDesc(email, OtpPurpose.PASSWORD_RESET))
                .thenReturn(Optional.of(otp));

        PasswordRecoveryDto.ResetRequest request = new PasswordRecoveryDto.ResetRequest(email, "123456", "NewPassword#123");

        assertThatThrownBy(() -> passwordRecoveryService.resetPassword(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already been used");
    }

    @Test
    @DisplayName("resetPassword: Throws exception when maximum attempts exceeded")
    void testResetPasswordMaxAttempts() throws Exception {
        String email = "seeker@manasvia.com";
        UserAccount user = UserAccount.builder().id(UUID.randomUUID()).email(email).build();
        OtpRequest otp = OtpRequest.builder()
                .email(email)
                .purpose(OtpPurpose.PASSWORD_RESET)
                .codeHash(hash("123456"))
                .attemptsCount(3)
                .expiresAt(Instant.now().plus(5, ChronoUnit.MINUTES))
                .build();

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(otpRequestRepository.findFirstByEmailAndPurposeOrderByCreatedAtDesc(email, OtpPurpose.PASSWORD_RESET))
                .thenReturn(Optional.of(otp));

        PasswordRecoveryDto.ResetRequest request = new PasswordRecoveryDto.ResetRequest(email, "123456", "NewPassword#123");

        assertThatThrownBy(() -> passwordRecoveryService.resetPassword(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Maximum verification attempts exceeded");
    }
}
