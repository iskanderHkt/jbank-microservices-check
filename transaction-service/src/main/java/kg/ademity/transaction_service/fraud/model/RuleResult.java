package kg.ademity.transaction_service.fraud.model;

/**
 * Result of a single fraud rule evaluation.
 */
public record RuleResult(
        FraudRuleType ruleType,
        RiskLevel riskLevel,
        int score,
        String description
) {
    /**
     * Creates a triggered result. Score and RiskLevel are taken from FraudRuleType.
     */
    public static RuleResult triggered(FraudRuleType ruleType, String description) {
        return new RuleResult(ruleType, ruleType.getRiskLevel(), ruleType.getScore(), description);
    }

    /**
     * Creates a not-triggered result (0 score, NONE risk level).
     */
    public static RuleResult notTriggered(FraudRuleType ruleType) {
        return new RuleResult(ruleType, RiskLevel.NONE, 0, null);
    }

    public boolean isTriggered() {
        return riskLevel != RiskLevel.NONE;
    }
}
