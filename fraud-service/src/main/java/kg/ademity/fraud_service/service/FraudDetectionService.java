package kg.ademity.fraud_service.service;

import kg.ademity.fraud_service.config.FraudProperties;
import kg.ademity.fraud_service.document.FraudCheckDocument;
import kg.ademity.fraud_service.dto.request.FraudCheckRequest;
import kg.ademity.fraud_service.model.FraudCheckResult;
import kg.ademity.fraud_service.model.FraudDecision;
import kg.ademity.fraud_service.model.RuleResult;
import kg.ademity.fraud_service.repository.FraudCheckRepository;
import kg.ademity.fraud_service.rule.FraudRule;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.instrumentation.annotations.WithSpan;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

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
     * Performs fraud check on a transaction using the request DTO.
     *
     * @param request FraudCheckRequest containing all transaction data
     * @return FraudCheckResult with decision and triggered rules
     */
    @WithSpan("fraud.check")
    public FraudCheckResult checkTransaction(FraudCheckRequest request) {
        LocalDateTime timestamp = request.getTimestampOrNow();

        log.info("Starting fraud check for transaction {} (amount: {}, from: {}, to: {})",
                request.transactionId(), request.amount(), request.fromAccountId(), request.toAccountId());

        // Evaluate all rules
        List<RuleResult> ruleResults = fraudRules.stream()
                .map(rule -> rule.evaluate(request))
                .toList();

        // Calculate total score
        int totalScore = ruleResults.stream()
                .mapToInt(RuleResult::score)
                .sum();

        // Make decision based on score
        FraudDecision decision = makeDecision(totalScore);

        // Build result
        FraudCheckResult result = new FraudCheckResult(
                request.transactionId(),
                request.fromAccountId(),
                request.toAccountId(),
                request.amount(),
                ruleResults,
                totalScore,
                decision,
                timestamp
        );

        Span.current().setAttribute("transaction.id", request.transactionId().toString());
        Span.current().setAttribute("fraud.score", totalScore);
        Span.current().setAttribute("fraud.decision", decision.name());

        // Save to MongoDB for audit trail
        saveCheckResult(result);

        log.info("Fraud check completed for transaction {}: {}", request.transactionId(), result.toSummary());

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
