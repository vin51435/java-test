package com.manasvia.backend.modules.identity.service.account;

import com.manasvia.backend.common.security.UserRole;
import com.manasvia.backend.modules.identity.dto.AccountDto;
import com.manasvia.backend.modules.identity.model.UserAccount;
import com.manasvia.backend.modules.identity.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetCurrentUserHandlerTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private GetCurrentUserHandler handler;

    @Test
    @DisplayName("handle should return mapped UserProfileResponse when user is found")
    void testGetCurrentUserSuccess() {
        UUID userId = UUID.randomUUID();
        UserAccount user = UserAccount.builder()
                .id(userId)
                .deviceFingerprint("fp-mock-account")
                .role(UserRole.GUEST)
                .active(true)
                .createdAt(Instant.now())
                .build();

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        AccountDto.ProfileResponse response = handler.handle(userId);

        assertThat(response).isNotNull();
        assertThat(response.id()).isEqualTo(userId);
        assertThat(response.deviceFingerprint()).isEqualTo("fp-mock-account");
        assertThat(response.role()).isEqualTo(UserRole.GUEST);
        assertThat(response.active()).isTrue();
    }

    @Test
    @DisplayName("handle should throw IllegalArgumentException when user does not exist")
    void testGetCurrentUserNotFound() {
        UUID unknownId = UUID.randomUUID();
        when(userRepository.findById(unknownId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> handler.handle(unknownId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("User not found: " + unknownId);
    }
}
