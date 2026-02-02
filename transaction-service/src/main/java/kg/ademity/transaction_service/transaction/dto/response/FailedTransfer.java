package kg.ademity.transaction_service.transaction.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import kg.ademity.transaction_service.transaction.dto.request.TransferRequest;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "Failed transfer details")
public record FailedTransfer(
        @Schema(description = "Source account ID")
        UUID fromAccountId,

        @Schema(description = "Destination account ID")
        UUID toAccountId,

        @Schema(description = "Transfer amount")
        BigDecimal amount,

        @Schema(description = "Transfer description")
        String description,

        @Schema(description = "Error message")
        String errorMessage,

        @Schema(description = "Error type")
        String errorType
) {
    public static FailedTransfer from(TransferRequest request, Exception e) {
        return new FailedTransfer(
                request.fromAccountId(),
                request.toAccountId(),
                request.amount(),
                request.description(),
                e.getMessage(),
                e.getClass().getSimpleName()
        );
    }
}
