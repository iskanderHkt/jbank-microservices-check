package kg.ademity.transaction_service.fraud.repository;

import kg.ademity.transaction_service.fraud.document.FraudCheckDocument;
import kg.ademity.transaction_service.fraud.model.FraudDecision;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * MongoDB repository for fraud check history.
 */
@Repository
public interface FraudCheckRepository extends MongoRepository<FraudCheckDocument, String> {

    Optional<FraudCheckDocument> findByTransactionId(UUID transactionId);

    List<FraudCheckDocument> findByFromAccountId(UUID fromAccountId);

    Page<FraudCheckDocument> findByDecision(FraudDecision decision, Pageable pageable);

    Page<FraudCheckDocument> findByDecisionAndManualReviewIsNull(FraudDecision decision, Pageable pageable);

    List<FraudCheckDocument> findByCheckedAtBetween(LocalDateTime from, LocalDateTime to);

    long countByDecision(FraudDecision decision);

    long countByCheckedAtBetweenAndDecision(LocalDateTime from, LocalDateTime to, FraudDecision decision);

    long countByDecisionAndManualReviewIsNull(FraudDecision decision);

    long countByDecisionAndManualReviewFinalDecision(FraudDecision decision, FraudDecision finalDecision);

    long countByCheckedAtBetween(LocalDateTime from, LocalDateTime to);

    long countByCheckedAtBetweenAndDecisionAndManualReviewIsNull(
            LocalDateTime from, LocalDateTime to, FraudDecision decision);

    long countByCheckedAtBetweenAndDecisionAndManualReviewFinalDecision(
            LocalDateTime from, LocalDateTime to, FraudDecision decision, FraudDecision finalDecision);
}
