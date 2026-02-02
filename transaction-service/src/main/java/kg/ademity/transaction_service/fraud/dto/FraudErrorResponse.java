package kg.ademity.transaction_service.fraud.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import kg.ademity.transaction_service.fraud.model.FraudDecision;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Error response for fraud-blocked transactions.
 */
@Schema(description = "Fraud detection error response")
public record FraudErrorResponse(
        @Schema(description = "HTTP status code", example = "403")
        int status,

        @Schema(description = "Error message")
        String message,

        @Schema(description = "Fraud decision")
        FraudDecision decision,

        @Schema(description = "Total risk score")
        int riskScore,

        @Schema(description = "Rules that triggered")
        List<String> triggeredRules,

        @Schema(description = "Timestamp")
        LocalDateTime timestamp
) {
}
