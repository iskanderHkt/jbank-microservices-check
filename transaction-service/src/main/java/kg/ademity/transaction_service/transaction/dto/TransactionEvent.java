package kg.ademity.transaction_service.transaction.dto;

import kg.ademity.transaction_service.transaction.entity.Transaction;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record TransactionEvent(
        UUID transactionId,
        UUID fromAccountId,
        UUID toAccountId,
        BigDecimal amount,
        String status,
        LocalDateTime createdAt,
        LocalDateTime completedAt
) {
    public static TransactionEvent from(Transaction tx) {
        return new TransactionEvent(
                tx.getId(),
                tx.getFromAccountId(),
                tx.getToAccountId(),
                tx.getAmount(),
                tx.getStatus().name(),
                tx.getCreatedAt(),
                tx.getCompletedAt()
        );
    }
}
