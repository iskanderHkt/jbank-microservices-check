package kg.ademity.transaction_service.transaction.repo;

import kg.ademity.transaction_service.transaction.entity.Transaction;
import kg.ademity.transaction_service.transaction.entity.TransactionStatus;
import kg.ademity.transaction_service.transaction.entity.TransactionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public interface TransactionRepository extends JpaRepository<Transaction, UUID> {

    @Query("SELECT t FROM Transaction t WHERE t.fromAccountId = :accountId OR t.toAccountId = :accountId ORDER BY t.createdAt DESC")
    Page<Transaction> findByAccountId(@Param("accountId") UUID accountId, Pageable pageable);

    @Query("SELECT t FROM Transaction t WHERE " +
            "(:accountId IS NULL OR t.fromAccountId = :accountId OR t.toAccountId = :accountId) " +
            "AND (:type IS NULL OR t.type = :type) " +
            "AND (:status IS NULL OR t.status = :status) " +
            "AND (:dateFrom IS NULL OR t.createdAt >= :dateFrom) " +
            "AND (:dateTo IS NULL OR t.createdAt <= :dateTo)")
    Page<Transaction> findWithFilters(
            @Param("accountId") UUID accountId,
            @Param("type") TransactionType type,
            @Param("status") TransactionStatus status,
            @Param("dateFrom") LocalDateTime dateFrom,
            @Param("dateTo") LocalDateTime dateTo,
            Pageable pageable);

    /**
     * Проверка наличия предыдущих переводов между счетами.
     * Используется правилом NEW_RECIPIENT.
     */
    @Query("SELECT COUNT(t) > 0 FROM Transaction t " +
            "WHERE t.fromAccountId = :fromAccountId " +
            "AND t.toAccountId = :toAccountId " +
            "AND t.type = 'TRANSFER' " +
            "AND t.status = 'COMPLETED'")
    boolean existsPreviousTransfer(
            @Param("fromAccountId") UUID fromAccountId,
            @Param("toAccountId") UUID toAccountId);

    /**
     * Расчёт средней суммы переводов за период.
     * Используется правилом UNUSUAL_AMOUNT.
     */
    @Query("SELECT AVG(t.amount) FROM Transaction t " +
            "WHERE t.fromAccountId = :accountId " +
            "AND t.type = 'TRANSFER' " +
            "AND t.status = 'COMPLETED' " +
            "AND t.createdAt >= :since")
    BigDecimal calculateAverageTransferAmount(
            @Param("accountId") UUID accountId,
            @Param("since") LocalDateTime since);
}