package kg.ademity.transaction_service.fraud.dto;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Response DTO for fraud detection statistics.
 */
public record FraudStatisticsResponse(
        LocalDateTime periodStart,
        LocalDateTime periodEnd,
        long totalChecked,
        long autoApproved,
        long autoBlocked,
        long manualReview,
        long manualApproved,
        long manualRejected,
        long pendingReview,
        Map<String, Long> ruleTriggeredCounts
) {
}
