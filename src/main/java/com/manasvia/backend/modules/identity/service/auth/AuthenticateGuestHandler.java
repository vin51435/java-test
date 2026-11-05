package com.manasvia.backend.modules.identity.service.auth;

import com.manasvia.backend.common.security.JwtService;
import com.manasvia.backend.common.security.UserRole;
import com.manasvia.backend.modules.identity.dto.AuthDto;
import com.manasvia.backend.modules.identity.model.RefreshToken;
import com.manasvia.backend.modules.identity.model.UserAccount;
import com.manasvia.backend.modules.identity.repository.RefreshTokenRepository;
import com.manasvia.backend.modules.identity.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Command Service responsible for anonymous guest onboarding and session creation.
 * Encapsulates the entire guest authentication transaction as a Single-Action Feature Service.
 */
@Service
@RequiredArgsConstructor
public class AuthenticateGuestHandler {

    private static final Logger log = LoggerFactory.getLogger(AuthenticateGuestHandler.class);

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;

    /**
     * Authenticates an anonymous guest device.
     * If the device fingerprint already exists, resolves the existing account.
     * Otherwise, creates a brand-new guest user account and persists session tokens.
     */
    @Transactional
    public AuthDto.TokenResponse handle(AuthDto.GuestRequest request) {
        final String fingerprint = request.deviceFingerprint().trim();

        UserAccount user = userRepository.findByDeviceFingerprint(fingerprint)
                .map(existing -> {
                    log.info("Existing guest device resolved: [id={}, role={}]", existing.getId(), existing.getRole());
                    return existing;
                })
                .orElseGet(() -> {
                    log.info("Registering new guest account for device fingerprint prefix: [{}...]",
                            fingerprint.substring(0, Math.min(8, fingerprint.length())));
                    UserAccount newAccount = UserAccount.createGuest(fingerprint);
                    return userRepository.save(newAccount);
                });

        // Generate stateless JWT access token
        String accessToken = jwtService.generateGuestToken(user.getId());

        // Generate secure 60-day refresh token
        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .token(UUID.randomUUID().toString())
                .expiresAt(Instant.now().plus(60, ChronoUnit.DAYS))
                .revoked(false)
                .build();
        refreshTokenRepository.save(refreshToken);

        long expiresInSeconds = jwtService.getGuestTokenExpirationMs() / 1000;

        return AuthDto.TokenResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken.getToken())
                .tokenType("Bearer")
                .expiresIn(expiresInSeconds)
                .userId(user.getId())
                .role(user.getRole())
                .build();
    }
}
