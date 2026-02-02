package kg.ademity.transaction_service.fraud.service;

import kg.ademity.transaction_service.fraud.document.FraudCheckDocument;
import kg.ademity.transaction_service.fraud.dto.FraudCheckResponse;
import kg.ademity.transaction_service.fraud.dto.FraudStatisticsResponse;
import kg.ademity.transaction_service.fraud.dto.ReviewRequest;
import kg.ademity.transaction_service.fraud.model.FraudDecision;
import kg.ademity.transaction_service.fraud.model.FraudRuleType;
import kg.ademity.transaction_service.fraud.repository.FraudCheckRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Service for admin operations on fraud checks.
 * Handles manual review approval/rejection and statistics.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class FraudAdminService {

    private final FraudCheckRepository fraudCheckRepository;

    /**
     * Get all fraud checks pending manual review.
     */
    public Page<FraudCheckResponse> getPendingReviews(Pageable pageable) {
        return fraudCheckRepository
                .findByDecisionAndManualReviewIsNull(FraudDecision.MANUAL_REVIEW, pageable)
                .map(FraudCheckResponse::from);
    }

    /**
     * Get fraud check by transaction ID.
     */
    public FraudCheckResponse getByTransactionId(UUID transactionId) {
        return fraudCheckRepository.findByTransactionId(transactionId)
                .map(FraudCheckResponse::from)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Fraud check not found for transaction: " + transactionId));
    }

    /**
     * Get fraud check by MongoDB document ID.
     */
    public FraudCheckResponse getById(String id) {
        return fraudCheckRepository.findById(id)
                .map(FraudCheckResponse::from)
                .orElseThrow(() -> new IllegalArgumentException("Fraud check not found: " + id));
    }

    /**
     * Review a transaction (approve or reject).
     *
     * @param id         MongoDB document ID
     * @param request    Review decision and comment
     * @param reviewedBy Admin username who performed the review
     * @return Updated fraud check response
     */
    public FraudCheckResponse review(String id, ReviewRequest request, String reviewedBy) {
        FraudCheckDocument document = fraudCheckRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Fraud check not found: " + id));

        if (document.getDecision() != FraudDecision.MANUAL_REVIEW) {
            throw new IllegalStateException(
                    "Only transactions with MANUAL_REVIEW status can be reviewed. Current status: " + document.getDecision());
        }

        if (document.getManualReview() != null) {
            throw new IllegalStateException(
                    "Transaction already reviewed by " + document.getManualReview().getReviewedBy());
        }

        if (request.decision() == FraudDecision.MANUAL_REVIEW) {
            throw new IllegalArgumentException("Final decision cannot be MANUAL_REVIEW. Use APPROVED or BLOCKED.");
        }

        FraudCheckDocument.ManualReview manualReview = FraudCheckDocument.ManualReview.builder()
                .reviewedBy(reviewedBy)
                .reviewedAt(LocalDateTime.now())
                .finalDecision(request.decision())
                .comment(request.comment())
                .build();

        document.setManualReview(manualReview);
        FraudCheckDocument saved = fraudCheckRepository.save(document);

        log.info("Transaction {} reviewed by {}: {} - {}",
                document.getTransactionId(), reviewedBy, request.decision(), request.comment());

        return FraudCheckResponse.from(saved);
    }

    /**
     * Get fraud statistics for a given period.
     */
    public FraudStatisticsResponse getStatistics(LocalDateTime from, LocalDateTime to) {
        long totalChecked = fraudCheckRepository.countByCheckedAtBetween(from, to);
        long autoApproved = fraudCheckRepository.countByCheckedAtBetweenAndDecision(from, to, FraudDecision.APPROVED);
        long autoBlocked = fraudCheckRepository.countByCheckedAtBetweenAndDecision(from, to, FraudDecision.BLOCKED);
        long manualReview = fraudCheckRepository.countByCheckedAtBetweenAndDecision(from, to, FraudDecision.MANUAL_REVIEW);

        long pendingReview = fraudCheckRepository
                .countByCheckedAtBetweenAndDecisionAndManualReviewIsNull(from, to, FraudDecision.MANUAL_REVIEW);

        long manualApproved = fraudCheckRepository
                .countByCheckedAtBetweenAndDecisionAndManualReviewFinalDecision(from, to, FraudDecision.MANUAL_REVIEW, FraudDecision.APPROVED);

        long manualRejected = fraudCheckRepository
                .countByCheckedAtBetweenAndDecisionAndManualReviewFinalDecision(from, to, FraudDecision.MANUAL_REVIEW, FraudDecision.BLOCKED);

        // Count triggered rules
        Map<String, Long> ruleTriggeredCounts = countTriggeredRules(from, to);

        return new FraudStatisticsResponse(
                from,
                to,
                totalChecked,
                autoApproved,
                autoBlocked,
                manualReview,
                manualApproved,
                manualRejected,
                pendingReview,
                ruleTriggeredCounts
        );
    }

    /**
     * Count how many times each rule was triggered in the given period.
     */
    private Map<String, Long> countTriggeredRules(LocalDateTime from, LocalDateTime to) {
        List<FraudCheckDocument> documents = fraudCheckRepository.findByCheckedAtBetween(from, to);

        Map<String, Long> counts = new HashMap<>();
        for (FraudRuleType ruleType : FraudRuleType.values()) {
            counts.put(ruleType.name(), 0L);
        }

        for (FraudCheckDocument doc : documents) {
            if (doc.getTriggeredRules() != null) {
                for (FraudCheckDocument.TriggeredRule rule : doc.getTriggeredRules()) {
                    counts.merge(rule.getRuleType().name(), 1L, Long::sum);
                }
            }
        }

        return counts;
    }
}
