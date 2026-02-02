package kg.ademity.transaction_service.fraud.model;

import lombok.Getter;

/**
 * Types of fraud detection rules with their score values.
 * This is the single source of truth for rule scoring.
 */
@Getter
public enum FraudRuleType {
    // Этап 1
    CRITICAL_AMOUNT(10, RiskLevel.CRITICAL),    // Rule 1: Amount >= 50,000
    NIGHT_TRANSACTION(3, RiskLevel.MEDIUM),     // Rule 2: Time between 02:00-05:00

    // Этап 2
    EXTREME_VELOCITY(10, RiskLevel.CRITICAL),   // Rule 3: >= 11 transactions per hour
    HIGH_VELOCITY(3, RiskLevel.MEDIUM),         // Rule 4: 6-10 transactions per hour
    ROUND_AMOUNT(3, RiskLevel.MEDIUM),          // Rule 5: Amount divisible by 1000
    NEW_RECIPIENT(1, RiskLevel.LOW),            // Rule 6: First transfer to this recipient

    // Этап 3
    LARGE_AMOUNT(1, RiskLevel.LOW),             // Rule 7: Amount 10,000-50,000
    UNUSUAL_AMOUNT(1, RiskLevel.LOW);           // Rule 8: Amount > 3x user's average

    private final int score;
    private final RiskLevel riskLevel;

    FraudRuleType(int score, RiskLevel riskLevel) {
        this.score = score;
        this.riskLevel = riskLevel;
    }
}
