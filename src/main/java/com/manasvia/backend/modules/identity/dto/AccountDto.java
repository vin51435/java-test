package com.manasvia.backend.modules.identity.dto;

import com.manasvia.backend.common.security.UserRole;
import com.manasvia.backend.modules.identity.model.UserAccount;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

/**
 * Cohesive collection of Data Transfer Objects governing User Account and Profile inspection.
 */
public final class AccountDto {

    private AccountDto() {}

    /**
     * Payload returning full account details of the currently authenticated session.
     */
    @Builder
    @Schema(name = "UserProfileResponse", description = "Detailed profile of the currently authenticated user session")
    public record ProfileResponse(
            @Schema(description = "Unique user identifier (UUID)", example = "f47ac10b-58cc-4372-a567-0e02b2c3d479")
            UUID id,

            @Schema(description = "Assigned security role in the platform", example = "GUEST")
            UserRole role,

            @Schema(description = "User display name", example = "Arjuna")
            String displayName,

            @Schema(description = "Linked verified email address (populated if upgraded via Google or email)", example = "user@example.com")
            String email,

            @Schema(description = "Email verification timestamp (null if unverified or guest)", example = "2026-10-28T10:00:00Z")
            Instant emailVerifiedAt,

            @Schema(description = "Client device hardware identifier / fingerprint")
            String deviceFingerprint,

            @Schema(description = "Account registration timestamp")
            Instant createdAt,

            @Schema(description = "Whether the account is active")
            boolean active
    ) {
        public static ProfileResponse from(UserAccount user) {
            return new ProfileResponse(
                    user.getId(),
                    user.getRole(),
                    user.getDisplayName(),
                    user.getEmail(),
                    user.getEmailVerifiedAt(),
                    user.getDeviceFingerprint(),
                    user.getCreatedAt(),
                    user.isActive()
            );
        }
    }
}
