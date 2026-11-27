package com.manasvia.backend.modules.identity.repository;

import com.manasvia.backend.modules.identity.model.UserAccount;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/** Data access operations for {@link UserAccount} entities. */
@Repository
public interface UserRepository extends JpaRepository<UserAccount, UUID> {

  Optional<UserAccount> findByDeviceFingerprint(String deviceFingerprint);

  Optional<UserAccount> findByEmail(String email);

  Optional<UserAccount> findByGoogleId(String googleId);

  boolean existsByDeviceFingerprint(String deviceFingerprint);
}
