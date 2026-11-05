package com.manasvia.backend.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Domain exception hierarchy governing authentication, session, and token rotation failures.
 * Groups related failure subtypes as static nested classes to prevent micro-file sprawl.
 */
public class AuthException extends RuntimeException {

    private final String errorCode;
    private final HttpStatus status;

    public AuthException(String message) {
        this("AUTHENTICATION_FAILED", message, HttpStatus.UNAUTHORIZED);
    }

    public AuthException(String errorCode, String message) {
        this(errorCode, message, HttpStatus.UNAUTHORIZED);
    }

    public AuthException(String errorCode, String message, HttpStatus status) {
        super(message);
        this.errorCode = errorCode;
        this.status = status;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public HttpStatus getStatus() {
        return status;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Domain Subtypes (Static Nested Classes)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Thrown when an invalid, non-existent, or malformed authentication or refresh token is received.
     */
    public static class InvalidToken extends AuthException {
        public InvalidToken(String message) {
            super("INVALID_TOKEN", message);
        }
    }

    /**
     * Thrown when an incoming refresh token has been explicitly revoked.
     */
    public static class TokenRevoked extends AuthException {
        public TokenRevoked(String message) {
            super("TOKEN_REVOKED", message);
        }
    }

    /**
     * Thrown when an incoming refresh token has exceeded its expiration lifespan.
     */
    public static class TokenExpired extends AuthException {
        public TokenExpired(String message) {
            super("TOKEN_EXPIRED", message);
        }
    }

    /**
     * Thrown when an authentication attempt is made against a deactivated or suspended user account.
     */
    public static class AccountInactive extends AuthException {
        public AccountInactive(String message) {
            super("ACCOUNT_INACTIVE", message);
        }
    }
}
