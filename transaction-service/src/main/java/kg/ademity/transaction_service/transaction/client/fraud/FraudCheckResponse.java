package kg.ademity.transaction_service.transaction.client.fraud;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Response DTO for fraud check from fraud-service.
 */
public record FraudCheckResponse(
        String id,
        UUID transactionId,
        UUID fromAccountId,
        UUID toAccountId,
        BigDecimal amount,
        List<TriggeredRuleResponse> triggeredRules,
        int totalScore,
        FraudDecision decision,
        LocalDateTime checkedAt,
        ManualReviewResponse manualReview
) {
    public record TriggeredRuleResponse(
            String ruleType,
            String riskLevel,
            int score,
            String description
    ) {}

    public record ManualReviewResponse(
            String reviewedBy,
            LocalDateTime reviewedAt,
            FraudDecision finalDecision,
            String comment
    ) {}

    /**
     * Final decision made by the fraud detection system.
     */
    public enum FraudDecision {
        APPROVED,
        MANUAL_REVIEW,
        BLOCKED
    }
}
