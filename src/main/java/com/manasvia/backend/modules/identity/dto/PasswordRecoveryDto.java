package com.manasvia.backend.modules.identity.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Cohesive collection of Data Transfer Objects governing the Password Recovery Lifecycle. Groups
 * multi-step state machine payloads (forgot password OTP dispatch and password reset).
 */
public final class PasswordRecoveryDto {

  private PasswordRecoveryDto() {}

  /** Payload sent to initiate a password recovery email dispatch. */
  @Schema(
      name = "ForgotPasswordRequest",
      description = "Request payload to initiate password recovery via email OTP")
  public record ForgotRequest(
      @NotBlank(message = "Email is required")
          @Email(message = "Invalid email format")
          @Schema(
              description = "Registered account email address",
              example = "seeker@manasvia.com",
              requiredMode = Schema.RequiredMode.REQUIRED)
          String email) {}

  /** Payload sent to reset account password using a verified OTP. */
  @Schema(
      name = "ResetPasswordRequest",
      description = "Request payload to reset account password using verified OTP")
  public record ResetRequest(
      @NotBlank(message = "Email is required")
          @Email(message = "Invalid email format")
          @Schema(
              description = "Registered account email address",
              example = "seeker@manasvia.com",
              requiredMode = Schema.RequiredMode.REQUIRED)
          String email,
      @NotBlank(message = "OTP code is required")
          @Pattern(regexp = "^[0-9]{6}$", message = "OTP must be a 6-digit numeric code")
          @Schema(
              description = "6-digit OTP code received via email",
              example = "482910",
              requiredMode = Schema.RequiredMode.REQUIRED)
          String otpCode,
      @NotBlank(message = "New password is required")
          @Size(min = 8, max = 64, message = "Password must be between 8 and 64 characters")
          @Schema(
              description = "New secure password",
              example = "ShantiSecure#2026",
              requiredMode = Schema.RequiredMode.REQUIRED)
          String newPassword) {}
}
