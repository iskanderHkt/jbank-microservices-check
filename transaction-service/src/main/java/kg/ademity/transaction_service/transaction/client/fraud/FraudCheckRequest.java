package kg.ademity.transaction_service.transaction.client.fraud;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Request DTO for fraud check to fraud-service.
 * Contains pre-computed data that fraud-service cannot access directly.
 */
public record FraudCheckRequest(
        UUID transactionId,
        UUID fromAccountId,
        UUID toAccountId,
        BigDecimal amount,
        boolean isNewRecipient,
        BigDecimal averageTransferAmount,
        LocalDateTime timestamp
) {
}
