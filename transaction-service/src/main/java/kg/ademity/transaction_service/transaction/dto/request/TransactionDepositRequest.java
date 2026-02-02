package kg.ademity.transaction_service.transaction.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "Request to deposit money")
public record TransactionDepositRequest(
        @Schema(description = "Destination account ID", example = "323e4567-e89b-12d3-a456-426614174000", required = true)
        @NotNull(message = "Account ID is required")
        UUID toAccountId,

        @Schema(description = "Amount to deposit", example = "500.00", required = true)
        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
        BigDecimal amount,

        @Schema(description = "Deposit description", example = "Cash deposit")
        @Size(max = 255, message = "Description must not exceed 255 characters")
        String description
) {
}
