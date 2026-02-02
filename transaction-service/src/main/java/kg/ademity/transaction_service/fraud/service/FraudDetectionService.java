package kg.ademity.transaction_service.fraud.service;

import kg.ademity.transaction_service.fraud.config.FraudProperties;
import kg.ademity.transaction_service.fraud.document.FraudCheckDocument;
import kg.ademity.transaction_service.fraud.model.FraudCheckResult;
import kg.ademity.transaction_service.fraud.model.FraudDecision;
import kg.ademity.transaction_service.fraud.model.RuleResult;
import kg.ademity.transaction_service.fraud.repository.FraudCheckRepository;
import kg.ademity.transaction_service.fraud.rule.FraudRule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Main fraud detection service.
 * Coordinates all fraud rules and makes the final decision.
 */
@Service
@Slf4j
public class FraudDetectionService {

    private final List<FraudRule> fraudRules;
    private final FraudProperties fraudProperties;
    private final FraudCheckRepository fraudCheckRepository;

    public FraudDetectionService(
            List<FraudRule> fraudRules,
            FraudProperties fraudProperties,
            FraudCheckRepository fraudCheckRepository
    ) {
        this.fraudRules = fraudRules;
        this.fraudProperties = fraudProperties;
        this.fraudCheckRepository = fraudCheckRepository;
        log.info("FraudDetectionService initialized with {} rules: {}",
                fraudRules.size(),
                fraudRules.stream().map(r -> r.getRuleType().name()).toList());
    }

    /**
     * Performs fraud check on a transaction.
     *
     * @param transactionId Unique ID for this transaction (can be pre-generated)
     * @param fromAccountId Source account
     * @param toAccountId   Destination account
     * @param amount        Transaction amount
     * @return FraudCheckResult with decision and triggered rules
     */
    public FraudCheckResult checkTransaction(
            UUID transactionId,
            UUID fromAccountId,
            UUID toAccountId,
            BigDecimal amount
    ) {
        return checkTransaction(transactionId, fromAccountId, toAccountId, amount, LocalDateTime.now());
    }

    /**
     * Performs fraud check with explicit timestamp (useful for testing).
     */
    public FraudCheckResult checkTransaction(
            UUID transactionId,
            UUID fromAccountId,
            UUID toAccountId,
            BigDecimal amount,
            LocalDateTime timestamp
    ) {
        log.info("Starting fraud check for transaction {} (amount: {}, from: {}, to: {})",
                transactionId, amount, fromAccountId, toAccountId);

        // Evaluate all rules
        List<RuleResult> ruleResults = fraudRules.stream()
                .map(rule -> rule.evaluate(fromAccountId, toAccountId, amount, timestamp))
                .toList();

        // Calculate total score
        int totalScore = ruleResults.stream()
                .mapToInt(RuleResult::score)
                .sum();

        // Make decision based on score
        FraudDecision decision = makeDecision(totalScore);

        // Build result
        FraudCheckResult result = new FraudCheckResult(
                transactionId,
                fromAccountId,
                toAccountId,
                amount,
                ruleResults,
                totalScore,
                decision,
                timestamp
        );

        // Save to MongoDB for audit trail
        saveCheckResult(result);

        log.info("Fraud check completed for transaction {}: {}", transactionId, result.toSummary());

        return result;
    }

    /**
     * Makes final decision based on total risk score.
     */
    private FraudDecision makeDecision(int totalScore) {
        int blockThreshold = fraudProperties.getScoring().getBlockThreshold();
        int reviewThreshold = fraudProperties.getScoring().getReviewThreshold();

        if (totalScore >= blockThreshold) {
            return FraudDecision.BLOCKED;
        } else if (totalScore >= reviewThreshold) {
            return FraudDecision.MANUAL_REVIEW;
        } else {
            return FraudDecision.APPROVED;
        }
    }

    /**
     * Saves fraud check result to MongoDB for audit trail.
     */
    private void saveCheckResult(FraudCheckResult result) {
        try {
            List<FraudCheckDocument.TriggeredRule> triggeredRules = result.getActiveRules().stream()
                    .map(r -> FraudCheckDocument.TriggeredRule.builder()
                            .ruleType(r.ruleType())
                            .riskLevel(r.riskLevel())
                            .score(r.score())
                            .description(r.description())
                            .build())
                    .toList();

            FraudCheckDocument document = FraudCheckDocument.builder()
                    .transactionId(result.transactionId())
                    .fromAccountId(result.fromAccountId())
                    .toAccountId(result.toAccountId())
                    .amount(result.amount())
                    .triggeredRules(triggeredRules)
                    .totalScore(result.totalScore())
                    .decision(result.decision())
                    .checkedAt(result.checkedAt())
                    .build();

            fraudCheckRepository.save(document);
            log.debug("Saved fraud check result to MongoDB: {}", result.transactionId());
        } catch (Exception e) {
            // Don't fail the transaction if MongoDB is down
            log.error("Failed to save fraud check result to MongoDB: {}", e.getMessage());
        }
    }
}
