package com.manasvia.backend.modules.identity.controller;

import com.manasvia.backend.common.response.ApiResponse;
import com.manasvia.backend.common.security.UserPrincipal;
import com.manasvia.backend.modules.identity.dto.AccountDto;
import com.manasvia.backend.modules.identity.service.account.GetCurrentUserHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public REST Controller managing authenticated user account resources.
 * Follows the Command/Handler pattern, delegating directly to Single-Action Application Handlers.
 */
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "02. Users & Accounts", description = "User profile inspection, account state, and preferences")
public class UserController {

    private final GetCurrentUserHandler getCurrentUserHandler;

    /**
     * Retrieves account profile details for the currently authenticated session.
     *
     * @param principal Injected user identity from verified Bearer JWT.
     * @return Standard {@link ApiResponse} wrapping user account profile details.
     */
    @GetMapping("/me")
    @Operation(
            summary = "Fetch authenticated user account profile",
            description = "Returns current session identity details extracted from the validated Bearer JWT.",
            security = @SecurityRequirement(name = "BearerAuth")
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "User profile retrieved successfully."
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "401",
                    description = "Missing, expired, or invalid Bearer token."
            )
    })
    public ResponseEntity<ApiResponse<AccountDto.ProfileResponse>> getCurrentUser(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        AccountDto.ProfileResponse response = getCurrentUserHandler.handle(principal.id());
        return ResponseEntity.ok(ApiResponse.ok("User profile retrieved successfully", response));
    }
}
