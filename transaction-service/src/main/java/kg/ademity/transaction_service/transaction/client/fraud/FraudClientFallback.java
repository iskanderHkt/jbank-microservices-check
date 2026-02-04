package kg.ademity.transaction_service.transaction.client.fraud;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Fallback for FraudClient when fraud-service is unavailable.
 * Returns APPROVED to allow transactions to proceed (fail-open strategy).
 *
 * Alternative: Return BLOCKED for fail-safe strategy.
 */
@Component
@Slf4j
public class FraudClientFallback implements FraudClient {

    @Override
    public FraudCheckResponse checkTransaction(FraudCheckRequest request) {
        log.error("Fallback: fraud-service unavailable, allowing transaction {} to proceed",
                request.transactionId());

        // Fail-open strategy: approve transactions when fraud-service is down
        // Alternative: return BLOCKED for fail-safe strategy
        return new FraudCheckResponse(
                null,
                request.transactionId(),
                request.fromAccountId(),
                request.toAccountId(),
                request.amount(),
                List.of(),
                0,
                FraudCheckResponse.FraudDecision.APPROVED,
                LocalDateTime.now(),
                null
        );
    }
}
