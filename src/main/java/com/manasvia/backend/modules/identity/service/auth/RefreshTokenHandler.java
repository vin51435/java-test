package com.manasvia.backend.modules.identity.service.auth;

import com.manasvia.backend.common.exception.AuthException;
import com.manasvia.backend.common.security.JwtService;
import com.manasvia.backend.common.security.UserRole;
import com.manasvia.backend.modules.identity.dto.AuthDto;
import com.manasvia.backend.modules.identity.model.RefreshToken;
import com.manasvia.backend.modules.identity.model.UserAccount;
import com.manasvia.backend.modules.identity.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Command Service responsible for rotating expired access tokens using valid refresh tokens.
 * Encapsulates the token refresh lifecycle as a Single-Action Feature Service.
 */
@Service
@RequiredArgsConstructor
public class RefreshTokenHandler {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenHandler.class);

    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;

    /**
     * Refreshes an expired access token using a valid, non-revoked refresh token.
     */
    @Transactional
    public AuthDto.TokenRefreshResponse handle(AuthDto.RefreshTokenRequest request) {
        final String rawToken = request.refreshToken().trim();
        RefreshToken refreshToken = refreshTokenRepository.findByToken(rawToken)
                .orElseThrow(() -> new AuthException.InvalidToken("Invalid refresh token"));

        if (refreshToken.isRevoked()) {
            throw new AuthException.TokenRevoked("Refresh token has been revoked");
        }
        if (refreshToken.isExpired()) {
            throw new AuthException.TokenExpired("Refresh token has expired");
        }

        UserAccount user = refreshToken.getUser();
        if (!user.isActive()) {
            throw new AuthException.AccountInactive("User account is inactive");
        }

        String newAccessToken = user.getRole() == UserRole.GUEST
                ? jwtService.generateGuestToken(user.getId())
                : jwtService.generateToken(user.getId(), user.getRole());

        long expiresInSeconds = (user.getRole() == UserRole.GUEST
                ? jwtService.getGuestTokenExpirationMs()
                : jwtService.getAccessTokenExpirationMs()) / 1000;

        log.info("Access token successfully refreshed for user [{}]", user.getId());

        return AuthDto.TokenRefreshResponse.builder()
                .accessToken(newAccessToken)
                .tokenType("Bearer")
                .expiresIn(expiresInSeconds)
                .build();
    }
}
