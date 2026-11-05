package com.manasvia.backend.modules.identity.repository;

import com.manasvia.backend.modules.identity.model.OtpPurpose;
import com.manasvia.backend.modules.identity.model.OtpRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Data access operations for {@link OtpRequest} entities.
 */
@Repository
public interface OtpRequestRepository extends JpaRepository<OtpRequest, UUID> {

    /**
     * Resolves the most recent OTP request for a given email and purpose.
     */
    Optional<OtpRequest> findFirstByEmailAndPurposeOrderByCreatedAtDesc(String email, OtpPurpose purpose);
}
