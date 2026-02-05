package kg.ademity.jbank.e2e.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record FraudCheckDto(
        String id,
        UUID transactionId,
        UUID fromAccountId,
        UUID toAccountId,
        BigDecimal amount,
        List<RuleResultDto> triggeredRules,
        int totalScore,
        String decision,
        LocalDateTime checkedAt,
        ManualReviewDto manualReview
) {
    public record RuleResultDto(
            String ruleType,
            String riskLevel,
            int score,
            String description
    ) {}

    public record ManualReviewDto(
            String reviewedBy,
            LocalDateTime reviewedAt,
            String finalDecision,
            String comment
    ) {}
}
