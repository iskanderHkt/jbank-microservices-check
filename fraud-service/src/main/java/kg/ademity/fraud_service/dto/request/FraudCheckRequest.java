package kg.ademity.fraud_service.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Request DTO for fraud check from transaction-service.
 * Contains pre-computed data that fraud-service cannot access directly.
 */
public record FraudCheckRequest(
        @NotNull(message = "Transaction ID is required")
        UUID transactionId,

        @NotNull(message = "From account ID is required")
        UUID fromAccountId,

        @NotNull(message = "To account ID is required")
        UUID toAccountId,

        @NotNull(message = "Amount is required")
        @Positive(message = "Amount must be positive")
        BigDecimal amount,

        /**
         * Pre-computed by transaction-service:
         * true if no previous transfers from fromAccountId to toAccountId.
         */
        boolean isNewRecipient,

        /**
         * Pre-computed by transaction-service:
         * Average transfer amount for fromAccountId over the last 30 days.
         * Can be null if no transaction history.
         */
        BigDecimal averageTransferAmount,

        /**
         * Transaction timestamp (optional, defaults to now).
         */
        LocalDateTime timestamp
) {
    /**
     * Gets the timestamp, defaulting to now if not provided.
     */
    public LocalDateTime getTimestampOrNow() {
        return timestamp != null ? timestamp : LocalDateTime.now();
    }
}
