package kg.ademity.transaction_service.fraud.document;

import kg.ademity.transaction_service.fraud.model.FraudDecision;
import kg.ademity.transaction_service.fraud.model.FraudRuleType;
import kg.ademity.transaction_service.fraud.model.RiskLevel;
import lombok.Builder;
import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * MongoDB document for storing fraud check history.
 * Every transaction check is recorded here for audit and analytics.
 */
@Document(collection = "fraud_checks")
@Data
@Builder
public class FraudCheckDocument {

    @Id
    private String id;

    @Indexed
    private UUID transactionId;

    @Indexed
    private UUID fromAccountId;

    @Indexed
    private UUID toAccountId;

    private BigDecimal amount;

    private List<TriggeredRule> triggeredRules;

    private int totalScore;

    @Indexed
    private FraudDecision decision;

    private LocalDateTime checkedAt;

    // Manual review fields (populated when admin reviews)
    private ManualReview manualReview;

    /**
     * Embedded document for triggered rule details.
     */
    @Data
    @Builder
    public static class TriggeredRule {
        private FraudRuleType ruleType;
        private RiskLevel riskLevel;
        private int score;
        private String description;
    }

    /**
     * Embedded document for manual review (if decision was MANUAL_REVIEW).
     */
    @Data
    @Builder
    public static class ManualReview {
        private String reviewedBy;
        private LocalDateTime reviewedAt;
        private FraudDecision finalDecision;
        private String comment;
    }
}
