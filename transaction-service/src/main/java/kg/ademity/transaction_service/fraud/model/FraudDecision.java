package kg.ademity.transaction_service.fraud.model;

/**
 * Final decision made by the fraud detection system.
 */
public enum FraudDecision {
    APPROVED,           // Transaction allowed (score 0-4)
    MANUAL_REVIEW,      // Needs manual review (score 5-9)
    BLOCKED             // Automatically blocked (score >= 10)
}
