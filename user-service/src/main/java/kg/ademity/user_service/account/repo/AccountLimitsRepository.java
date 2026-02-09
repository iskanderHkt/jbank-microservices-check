package kg.ademity.user_service.account.repo;

import kg.ademity.user_service.account.entity.AccountLimits;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AccountLimitsRepository extends JpaRepository<AccountLimits, UUID> {

    Optional<AccountLimits> findByAccountId(UUID accountId);
}
