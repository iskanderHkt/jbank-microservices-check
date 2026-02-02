package kg.ademity.transaction_service.transaction.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import kg.ademity.transaction_service.transaction.entity.TransactionStatus;
import kg.ademity.transaction_service.transaction.entity.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Schema(description = "Transaction details")
public record TransactionResponse(
        @Schema(description = "Transaction ID", example = "523e4567-e89b-12d3-a456-426614174000")
        UUID id,

        @Schema(description = "Source account ID (null for deposits)", example = "323e4567-e89b-12d3-a456-426614174000")
        UUID fromAccountId,

        @Schema(description = "Destination account ID (null for withdrawals)", example = "423e4567-e89b-12d3-a456-426614174000")
        UUID toAccountId,

        @Schema(description = "Transaction amount", example = "500.00")
        BigDecimal amount,

        @Schema(description = "Transaction type", example = "TRANSFER")
        TransactionType type,

        @Schema(description = "Transaction status", example = "COMPLETED")
        TransactionStatus status,

        @Schema(description = "Transaction description", example = "Payment for services")
        String description,

        @Schema(description = "Created at")
        LocalDateTime createdAt,

        @Schema(description = "Completed at")
        LocalDateTime completedAt
) {
}
