package kg.ademity.user_service.user.repo;

import kg.ademity.user_service.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    @Modifying
    @Transactional
    void deleteByUsername(String username);

    @Modifying
    @Transactional
    @Query("UPDATE User u SET u.username = :username, u.updatedAt = :now WHERE u.id = :id")
    int updateUsernameById(@Param("username") String username, @Param("now") LocalDateTime now, @Param("id") UUID uuid);
}
