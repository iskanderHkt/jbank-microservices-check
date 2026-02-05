package kg.ademity.transaction_service.transaction.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Error response returned when a transaction is blocked by fraud detection.
 */
public record FraudErrorResponse(
        int status,
        String message,
        String decision,
        int totalScore,
        List<String> triggeredRules,
        LocalDateTime timestamp
) {}
