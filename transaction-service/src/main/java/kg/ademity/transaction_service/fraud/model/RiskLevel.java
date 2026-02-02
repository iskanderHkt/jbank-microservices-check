package kg.ademity.transaction_service.fraud.model;

import lombok.Getter;

/**
 * Risk level assigned by fraud detection rules.
 * Each level has a specific score weight.
 */
@Getter
public enum RiskLevel {
    CRITICAL(10),   // Immediate block (e.g., amount >= 50,000)
    HIGH(10),       // High risk (e.g., >= 11 transactions/hour)
    MEDIUM(3),      // Moderate risk (e.g., night transaction)
    LOW(1),         // Minor risk (e.g., new recipient)
    NONE(0);        // No risk detected

    private final int score;

    RiskLevel(int score) {
        this.score = score;
    }

}
