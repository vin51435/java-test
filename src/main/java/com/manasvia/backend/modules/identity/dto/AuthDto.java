package com.manasvia.backend.modules.identity.dto;

import com.manasvia.backend.common.security.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;

import java.util.UUID;

/**
 * Cohesive collection of Data Transfer Objects governing Session and Authentication operations.
 * Groups request and response records for guest onboarding and token rotation.
 */
public final class AuthDto {

    private AuthDto() {}

    /**
     * Payload sent by mobile client during anonymous guest session initialization.
     */
    @Schema(name = "GuestAuthRequest", description = "Anonymous guest authentication payload containing client device fingerprint")
    public record GuestRequest(
            @Schema(
                    description = "Unique client-side device identifier / hardware fingerprint",
                    example = "android-glance-9f82c47a1",
                    requiredMode = Schema.RequiredMode.REQUIRED
            )
            @NotBlank(message = "deviceFingerprint cannot be blank")
            @Size(min = 8, max = 255, message = "deviceFingerprint must be between 8 and 255 characters")
            String deviceFingerprint
    ) {}

    /**
     * Standard security response payload returned upon successful authentication.
     */
    @Builder
    @Schema(name = "TokenResponse", description = "Authentication response payload containing stateless Bearer JWT and session tokens")
    public record TokenResponse(
            @Schema(description = "Stateless HS256 JWT access token passed in 'Authorization: Bearer <token>'", example = "eyJhbGciOiJIUzI1NiIsIn...")
            String accessToken,

            @Schema(description = "Long-lived cryptographically secure refresh token for session rotation", example = "4a18f7c9-9520-410a-b3e1-889410ea0921")
            String refreshToken,

            @Schema(description = "HTTP Authorization token scheme", example = "Bearer")
            String tokenType,

            @Schema(description = "Access token time-to-live in seconds", example = "2592000")
            long expiresIn,

            @Schema(description = "Unique immutable identifier of the authenticated user account", example = "f47ac10b-58cc-4372-a567-0e02b2c3d479")
            UUID userId,

            @Schema(description = "Assigned security role in the Manasvia platform", example = "GUEST")
            UserRole role
    ) {
        public TokenResponse(String accessToken, String refreshToken, long expiresIn, UUID userId, UserRole role) {
            this(accessToken, refreshToken, "Bearer", expiresIn, userId, role);
        }
    }

    /**
     * Payload sent to refresh an expired JWT access token using a long-lived refresh token.
     */
    @Schema(name = "RefreshTokenRequest", description = "Refresh token rotation request")
    public record RefreshTokenRequest(
            @NotBlank(message = "refreshToken cannot be blank")
            @Schema(
                    description = "Valid unrevoked refresh token issued during previous authentication",
                    example = "4a18f7c9-9520-410a-b3e1-889410ea0921",
                    requiredMode = Schema.RequiredMode.REQUIRED
            )
            String refreshToken
    ) {}

    /**
     * Payload returned after validating a refresh token and generating a new access token.
     */
    @Builder
    @Schema(name = "TokenRefreshResponse", description = "Response returned after successful access token refresh")
    public record TokenRefreshResponse(
            @Schema(description = "Freshly issued stateless HS256 JWT access token")
            String accessToken,

            @Schema(description = "HTTP Authorization token scheme", example = "Bearer")
            String tokenType,

            @Schema(description = "Access token time-to-live in seconds", example = "2592000")
            long expiresIn
    ) {
        public TokenRefreshResponse(String accessToken, long expiresIn) {
            this(accessToken, "Bearer", expiresIn);
        }
    }
}
