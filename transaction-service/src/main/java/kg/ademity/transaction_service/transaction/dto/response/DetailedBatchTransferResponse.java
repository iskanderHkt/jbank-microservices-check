package kg.ademity.transaction_service.transaction.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Detailed batch transfer response with success/failure breakdown")
public record DetailedBatchTransferResponse(
        @Schema(description = "Total number of transfers attempted")
        int totalAttempted,

        @Schema(description = "Number of successful transfers")
        int successfulCount,

        @Schema(description = "Number of failed transfers")
        int failedCount,

        @Schema(description = "List of successful transfers")
        List<TransactionResponse> successful,

        @Schema(description = "List of failed transfers with error details")
        List<FailedTransfer> failed
) {
}
