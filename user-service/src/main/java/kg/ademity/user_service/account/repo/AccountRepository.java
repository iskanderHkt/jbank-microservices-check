package kg.ademity.user_service.account.repo;

import kg.ademity.user_service.account.entity.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountRepository extends JpaRepository<Account, UUID> {

    List<Account> findByUserId(UUID userId);

    Optional<Account> findByAccountNumber(String accountNumber);

    boolean existsByAccountNumber(String accountNumber);

    @Query("SELECT a FROM Account a WHERE a.user.id = :userId AND a.isActive = true")
    List<Account> findActiveAccountsByUserId(@Param("userId") UUID userId);

    @Query(value = """
            SELECT to_char(current_date, 'YYYYMMDD')
                   || lpad(nextval('account_number_seq')::text, 6, '0')
            """, nativeQuery = true)
    String nextAccountNumber();

    // Атомарное списание (debit)
    @Modifying
    @Query(value = """
            UPDATE accounts
            SET balance = balance - :amount,
                updated_at = CURRENT_TIMESTAMP
            WHERE id = :accountId
            AND balance >= :amount
            AND is_active = true
            """, nativeQuery = true)
    int debitAtomic(@Param("accountId") UUID accountId,
                    @Param("amount") BigDecimal amount);

    // Атомарное пополнение (credit)
    @Modifying
    @Query(value = """
            UPDATE accounts
            SET balance = balance + :amount,
                updated_at = CURRENT_TIMESTAMP
            WHERE id = :accountId
            AND is_active = true
            """, nativeQuery = true)
    int creditAtomic(@Param("accountId") UUID accountId,
                     @Param("amount") BigDecimal amount);
}
