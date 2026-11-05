package com.manasvia.backend.modules.identity.service.account;

import com.manasvia.backend.modules.identity.dto.AccountDto;
import com.manasvia.backend.modules.identity.model.UserAccount;
import com.manasvia.backend.modules.identity.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Query Service responsible for resolving the authenticated user's account profile.
 * Encapsulates the user inspection workflow as a Single-Action Feature Service.
 */
@Service
@RequiredArgsConstructor
public class GetCurrentUserHandler {

    private static final Logger log = LoggerFactory.getLogger(GetCurrentUserHandler.class);

    private final UserRepository userRepository;

    /**
     * Resolves the profile details for the specified user account ID.
     *
     * @param userId Unique UUID of the authenticated account.
     * @return Mapped {@link AccountDto.ProfileResponse} transfer object.
     */
    @Transactional(readOnly = true)
    public AccountDto.ProfileResponse handle(UUID userId) {
        log.debug("Resolving account profile for userId: [{}]", userId);

        UserAccount user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + userId));

        return AccountDto.ProfileResponse.from(user);
    }
}
