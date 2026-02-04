package kg.ademity.fraud_service.dto.response;

import kg.ademity.fraud_service.document.FraudCheckDocument;
import kg.ademity.fraud_service.model.FraudCheckResult;
import kg.ademity.fraud_service.model.FraudDecision;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Response DTO for fraud check details.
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
    ) {
        public static TriggeredRuleResponse from(FraudCheckDocument.TriggeredRule rule) {
            return new TriggeredRuleResponse(
                    rule.getRuleType().name(),
                    rule.getRiskLevel().name(),
                    rule.getScore(),
                    rule.getDescription()
            );
        }
    }

    public record ManualReviewResponse(
            String reviewedBy,
            LocalDateTime reviewedAt,
            FraudDecision finalDecision,
            String comment
    ) {
        public static ManualReviewResponse from(FraudCheckDocument.ManualReview review) {
            if (review == null) return null;
            return new ManualReviewResponse(
                    review.getReviewedBy(),
                    review.getReviewedAt(),
                    review.getFinalDecision(),
                    review.getComment()
            );
        }
    }

    /**
     * Create response from MongoDB document.
     */
    public static FraudCheckResponse from(FraudCheckDocument doc) {
        List<TriggeredRuleResponse> rules = doc.getTriggeredRules() != null
                ? doc.getTriggeredRules().stream().map(TriggeredRuleResponse::from).toList()
                : List.of();

        return new FraudCheckResponse(
                doc.getId(),
                doc.getTransactionId(),
                doc.getFromAccountId(),
                doc.getToAccountId(),
                doc.getAmount(),
                rules,
                doc.getTotalScore(),
                doc.getDecision(),
                doc.getCheckedAt(),
                ManualReviewResponse.from(doc.getManualReview())
        );
    }

    /**
     * Create response from FraudCheckResult (for immediate check response).
     */
    public static FraudCheckResponse from(FraudCheckResult result) {
        List<TriggeredRuleResponse> rules = result.getActiveRules().stream()
                .map(r -> new TriggeredRuleResponse(
                        r.ruleType().name(),
                        r.riskLevel().name(),
                        r.score(),
                        r.description()
                ))
                .toList();

        return new FraudCheckResponse(
                null, // id is set after MongoDB save
                result.transactionId(),
                result.fromAccountId(),
                result.toAccountId(),
                result.amount(),
                rules,
                result.totalScore(),
                result.decision(),
                result.checkedAt(),
                null // no manual review yet
        );
    }
}
