package kg.ademity.fraud_service.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Complete result of fraud detection check for a transaction.
 */
public record FraudCheckResult(
        UUID transactionId,
        UUID fromAccountId,
        UUID toAccountId,
        BigDecimal amount,
        List<RuleResult> triggeredRules,
        int totalScore,
        FraudDecision decision,
        LocalDateTime checkedAt
) {
    /**
     * Returns only the rules that were triggered (non-zero score).
     */
    public List<RuleResult> getActiveRules() {
        return triggeredRules.stream()
                .filter(RuleResult::isTriggered)
                .toList();
    }

    /**
     * Creates a summary string for logging.
     */
    public String toSummary() {
        var activeRules = getActiveRules();
        if (activeRules.isEmpty()) {
            return String.format("Decision: %s (score: %d) - No rules triggered", decision, totalScore);
        }

        var ruleNames = activeRules.stream()
                .map(r -> r.ruleType().name() + "(" + r.score() + ")")
                .toList();

        return String.format("Decision: %s (score: %d) - Rules: %s",
                decision, totalScore, String.join(", ", ruleNames));
    }
}
