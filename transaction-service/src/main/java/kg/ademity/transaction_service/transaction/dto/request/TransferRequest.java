package kg.ademity.transaction_service.transaction.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "Request to transfer money between accounts")
public record TransferRequest(
        @Schema(description = "Source account ID", example = "323e4567-e89b-12d3-a456-426614174000", required = true)
        @NotNull(message = "Source account ID is required")
        UUID fromAccountId,

        @Schema(description = "Destination account ID", example = "423e4567-e89b-12d3-a456-426614174000", required = true)
        @NotNull(message = "Destination account ID is required")
        UUID toAccountId,

        @Schema(description = "Amount to transfer", example = "500.00", required = true)
        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
        BigDecimal amount,

        @Schema(description = "Transaction description", example = "Payment for services")
        @Size(max = 255, message = "Description must not exceed 255 characters")
        String description
) {
}
