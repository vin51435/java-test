package com.manasvia.backend.modules.identity.controller;

import com.manasvia.backend.common.response.ApiResponse;
import com.manasvia.backend.modules.identity.dto.AuthDto;
import com.manasvia.backend.modules.identity.dto.PasswordRecoveryDto;
import com.manasvia.backend.modules.identity.service.auth.AuthenticateGuestHandler;
import com.manasvia.backend.modules.identity.service.auth.PasswordRecoveryService;
import com.manasvia.backend.modules.identity.service.auth.RefreshTokenHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public REST Controller handling anonymous guest authentication, session creation, token rotation,
 * and self-service password recovery workflows.
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "01. Authentication & Sessions", description = "Frictionless guest onboarding, token rotation, and credential exchange")
public class AuthController {

    private final AuthenticateGuestHandler authenticateGuestHandler;
    private final RefreshTokenHandler refreshTokenHandler;
    private final PasswordRecoveryService passwordRecoveryService;

    /**
     * Initializes or resumes a frictionless anonymous guest session for mobile clients.
     *
     * @param request Contains client device fingerprint.
     * @return Standard {@link ApiResponse} wrapping the issued Bearer access token and refresh token.
     */
    @PostMapping("/guest")
    @Operation(
            summary = "Initialize or resume anonymous guest session",
            description = "Idempotently resolves or registers a guest account using the provided device fingerprint. " +
                    "Returns a 30-day extended HS256 JWT access token and a 60-day refresh token."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Guest authenticated successfully. Returns valid access and refresh tokens."
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid request payload or blank device fingerprint."
            )
    })
    public ResponseEntity<ApiResponse<AuthDto.TokenResponse>> authenticateGuest(
            @Valid @RequestBody AuthDto.GuestRequest request
    ) {
        AuthDto.TokenResponse tokenResponse = authenticateGuestHandler.handle(request);
        return ResponseEntity.ok(ApiResponse.ok("Guest session initialized successfully", tokenResponse));
    }

    /**
     * Issues a fresh stateless access token using a valid, unrevoked refresh token.
     *
     * @param request Contains the long-lived refresh token.
     * @return Standard {@link ApiResponse} wrapping the new access token.
     */
    @PostMapping("/refresh")
    @Operation(
            summary = "Rotate access token using refresh token",
            description = "Validates the refresh token against the database and issues a fresh JWT access token without requiring re-login."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Access token successfully refreshed."
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid or blank refresh token."
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Refresh token expired or revoked."
            )
    })
    public ResponseEntity<ApiResponse<AuthDto.TokenRefreshResponse>> refreshToken(
            @Valid @RequestBody AuthDto.RefreshTokenRequest request
    ) {
        AuthDto.TokenRefreshResponse response = refreshTokenHandler.handle(request);
        return ResponseEntity.ok(ApiResponse.ok("Access token refreshed successfully", response));
    }

    /**
     * Initiates password recovery by sending a 6-digit OTP code to the requested email.
     *
     * @param request Contains registered account email.
     * @return Standard {@link ApiResponse} confirming code dispatch.
     */
    @PostMapping("/forgot-password")
    @Operation(
            summary = "Initiate password recovery via email OTP",
            description = "Sends a cryptographically secure 6-digit OTP to the provided email if registered. Enforces a 60-second cooldown."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Password recovery code dispatched if email is registered."
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid email format or cooldown period active."
            )
    })
    public ResponseEntity<ApiResponse<Void>> forgotPassword(
            @Valid @RequestBody PasswordRecoveryDto.ForgotRequest request
    ) {
        passwordRecoveryService.initiateForgotPassword(request);
        return ResponseEntity.ok(ApiResponse.ok("If an account is associated with this email, a reset code has been sent.", null));
    }

    /**
     * Validates the submitted OTP and resets the account password.
     *
     * @param request Contains email, 6-digit OTP code, and new secure password.
     * @return Standard {@link ApiResponse} confirming password update.
     */
    @PostMapping("/reset-password")
    @Operation(
            summary = "Reset account password using OTP",
            description = "Validates the 6-digit OTP code and updates the password hash. Invalidates all active sessions."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "Password reset successfully. Please log in with your new credentials."
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "Invalid OTP code, expired code, or maximum attempts exceeded."
            )
    })
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody PasswordRecoveryDto.ResetRequest request
    ) {
        passwordRecoveryService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.ok("Password has been successfully reset. Please log in with your new credentials.", null));
    }
}
