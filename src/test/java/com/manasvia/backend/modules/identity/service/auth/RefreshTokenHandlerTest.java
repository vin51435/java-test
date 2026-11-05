package com.manasvia.backend.modules.identity.service.auth;

import com.manasvia.backend.common.exception.AuthException;
import com.manasvia.backend.common.security.JwtService;
import com.manasvia.backend.modules.identity.dto.AuthDto;
import com.manasvia.backend.modules.identity.model.RefreshToken;
import com.manasvia.backend.modules.identity.model.UserAccount;
import com.manasvia.backend.modules.identity.repository.RefreshTokenRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenHandlerTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private RefreshTokenHandler handler;

    @Test
    @DisplayName("handle should successfully issue new access token for valid active guest refresh token")
    void testRefreshValidGuestToken() {
        UUID userId = UUID.randomUUID();
        UserAccount user = UserAccount.createGuest("fp-123");
        user.setId(userId);

        RefreshToken refreshToken = RefreshToken.builder()
                .token("valid-refresh-token")
                .user(user)
                .expiresAt(Instant.now().plus(30, ChronoUnit.DAYS))
                .revoked(false)
                .build();

        when(refreshTokenRepository.findByToken("valid-refresh-token")).thenReturn(Optional.of(refreshToken));
        when(jwtService.generateGuestToken(userId)).thenReturn("fresh.access.token");
        when(jwtService.getGuestTokenExpirationMs()).thenReturn(2592000000L);

        AuthDto.TokenRefreshResponse response = handler.handle(new AuthDto.RefreshTokenRequest("valid-refresh-token"));

        assertThat(response).isNotNull();
        assertThat(response.accessToken()).isEqualTo("fresh.access.token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(2592000L);
    }

    @Test
    @DisplayName("handle should throw InvalidToken when token not found")
    void testRefreshNonexistentToken() {
        when(refreshTokenRepository.findByToken("unknown-token")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> handler.handle(new AuthDto.RefreshTokenRequest("unknown-token")))
                .isInstanceOf(AuthException.InvalidToken.class)
                .hasMessage("Invalid refresh token");
    }

    @Test
    @DisplayName("handle should throw TokenRevoked when token is revoked")
    void testRefreshRevokedToken() {
        RefreshToken token = RefreshToken.builder()
                .token("revoked-token")
                .revoked(true)
                .expiresAt(Instant.now().plus(10, ChronoUnit.DAYS))
                .build();

        when(refreshTokenRepository.findByToken("revoked-token")).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> handler.handle(new AuthDto.RefreshTokenRequest("revoked-token")))
                .isInstanceOf(AuthException.TokenRevoked.class)
                .hasMessage("Refresh token has been revoked");
    }

    @Test
    @DisplayName("handle should throw TokenExpired when token has expired")
    void testRefreshExpiredToken() {
        RefreshToken token = RefreshToken.builder()
                .token("expired-token")
                .revoked(false)
                .expiresAt(Instant.now().minus(1, ChronoUnit.DAYS))
                .build();

        when(refreshTokenRepository.findByToken("expired-token")).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> handler.handle(new AuthDto.RefreshTokenRequest("expired-token")))
                .isInstanceOf(AuthException.TokenExpired.class)
                .hasMessage("Refresh token has expired");
    }

    @Test
    @DisplayName("handle should throw AccountInactive when user account is deactivated")
    void testRefreshInactiveAccount() {
        UserAccount inactiveUser = UserAccount.createGuest("fp-xyz");
        inactiveUser.setActive(false);

        RefreshToken token = RefreshToken.builder()
                .token("token-for-inactive")
                .user(inactiveUser)
                .revoked(false)
                .expiresAt(Instant.now().plus(10, ChronoUnit.DAYS))
                .build();

        when(refreshTokenRepository.findByToken("token-for-inactive")).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> handler.handle(new AuthDto.RefreshTokenRequest("token-for-inactive")))
                .isInstanceOf(AuthException.AccountInactive.class)
                .hasMessage("User account is inactive");
    }
}
