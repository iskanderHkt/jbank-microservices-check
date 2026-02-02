package kg.ademity.user_service.user.repo;

import kg.ademity.user_service.user.entity.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserProfileRepository extends JpaRepository<UserProfile, UUID> {

    Optional<UserProfile> findByUserId(UUID userId);

    Optional<UserProfile> findByEmail(String email);

    boolean existsByEmail(String email);
}
