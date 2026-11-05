package com.manasvia.backend.modules.identity.service.auth;

import com.manasvia.backend.common.security.JwtService;
import com.manasvia.backend.common.security.UserRole;
import com.manasvia.backend.modules.identity.dto.AuthDto;
import com.manasvia.backend.modules.identity.model.RefreshToken;
import com.manasvia.backend.modules.identity.model.UserAccount;
import com.manasvia.backend.modules.identity.repository.RefreshTokenRepository;
import com.manasvia.backend.modules.identity.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticateGuestHandlerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthenticateGuestHandler handler;

    @Test
    @DisplayName("handle should create a new guest account when device fingerprint does not exist")
    void testAuthenticateNewGuest() {
        String fingerprint = "test-device-fp-1";
        UUID userId = UUID.randomUUID();
        UserAccount newAccount = UserAccount.createGuest(fingerprint);
        newAccount.setId(userId);

        when(userRepository.findByDeviceFingerprint(fingerprint)).thenReturn(Optional.empty());
        when(userRepository.save(any(UserAccount.class))).thenReturn(newAccount);
        when(jwtService.generateGuestToken(userId)).thenReturn("mock.access.token");
        when(jwtService.getGuestTokenExpirationMs()).thenReturn(2592000000L);

        AuthDto.TokenResponse response = handler.handle(new AuthDto.GuestRequest(fingerprint));

        assertThat(response).isNotNull();
        assertThat(response.accessToken()).isEqualTo("mock.access.token");
        assertThat(response.userId()).isEqualTo(userId);
        assertThat(response.role()).isEqualTo(UserRole.GUEST);
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.refreshToken()).isNotBlank();

        verify(userRepository).save(any(UserAccount.class));
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    @DisplayName("handle should resolve existing user account when device fingerprint already exists")
    void testAuthenticateExistingGuest() {
        String fingerprint = "existing-device-fp-2";
        UUID existingUserId = UUID.randomUUID();
        UserAccount existingAccount = UserAccount.builder()
                .id(existingUserId)
                .deviceFingerprint(fingerprint)
                .role(UserRole.GUEST)
                .active(true)
                .build();

        when(userRepository.findByDeviceFingerprint(fingerprint)).thenReturn(Optional.of(existingAccount));
        when(jwtService.generateGuestToken(existingUserId)).thenReturn("mock.existing.token");
        when(jwtService.getGuestTokenExpirationMs()).thenReturn(2592000000L);

        AuthDto.TokenResponse response = handler.handle(new AuthDto.GuestRequest(fingerprint));

        assertThat(response).isNotNull();
        assertThat(response.accessToken()).isEqualTo("mock.existing.token");
        assertThat(response.userId()).isEqualTo(existingUserId);
        assertThat(response.role()).isEqualTo(UserRole.GUEST);

        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }
}
