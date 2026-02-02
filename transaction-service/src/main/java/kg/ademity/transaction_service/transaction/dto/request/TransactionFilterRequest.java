package kg.ademity.transaction_service.transaction.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import kg.ademity.transaction_service.transaction.entity.TransactionStatus;
import kg.ademity.transaction_service.transaction.entity.TransactionType;

import java.time.LocalDateTime;
import java.util.UUID;

@Schema(description = "Transaction filter criteria")
public record TransactionFilterRequest(
    @Schema(description = "Filter by account ID", example = "323e4567-e89b-12d3-a456-426614174000")
    UUID accountId,

    @Schema(description = "Filter by transaction type", example = "TRANSFER")
    TransactionType type,

    @Schema(description = "Filter by transaction status", example = "COMPLETED")
    TransactionStatus status,

    @Schema(description = "Filter from date", example = "2024-01-01T00:00:00")
    LocalDateTime dateFrom,

    @Schema(description = "Filter to date", example = "2024-12-31T23:59:59")
    LocalDateTime dateTo,

    @Schema(description = "Page number (0-indexed)", example = "0")
    @PositiveOrZero(message = "Page must be non-negative")
    Integer page,

    @Schema(description = "Page size", example = "20")
    @Positive(message = "Size must be positive")
    Integer size
) {
    public TransactionFilterRequest {
        if (page == null) page = 0;
        if (size == null) size = 20;
    }
}
