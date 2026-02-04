package kg.ademity.fraud_service.rule;

import kg.ademity.fraud_service.config.FraudProperties;
import kg.ademity.fraud_service.dto.request.FraudCheckRequest;
import kg.ademity.fraud_service.model.FraudRuleType;
import kg.ademity.fraud_service.model.RuleResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Rule 8: UNUSUAL AMOUNT
 * Triggers when current amount > 3x user's average over the last 30 days.
 *
 * Each user has a spending pattern. A sudden spike may indicate:
 * - Stolen credentials being exploited
 * - Social engineering attack on the user
 *
 * NOTE: The averageTransferAmount is pre-computed by transaction-service
 * since it has access to the TransactionRepository.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class UnusualAmountRule implements FraudRule {

    private final FraudProperties fraudProperties;

    @Override
    public FraudRuleType getRuleType() {
        return FraudRuleType.UNUSUAL_AMOUNT;
    }

    @Override
    public RuleResult evaluate(FraudCheckRequest request) {
        int days = fraudProperties.getRules().getUnusualAmountDays();
        int multiplier = fraudProperties.getRules().getUnusualAmountMultiplier();

        BigDecimal averageAmount = request.averageTransferAmount();

        // If no history (null or zero), skip this rule (new users shouldn't be penalized)
        if (averageAmount == null || averageAmount.compareTo(BigDecimal.ZERO) == 0) {
            log.debug("No transaction history for account {}, skipping UNUSUAL_AMOUNT check", request.fromAccountId());
            return RuleResult.notTriggered(FraudRuleType.UNUSUAL_AMOUNT);
        }

        BigDecimal threshold = averageAmount.multiply(BigDecimal.valueOf(multiplier));

        if (request.amount().compareTo(threshold) > 0) {
            String description = String.format(
                    "Amount %s exceeds %dx average (%s) over last %d days. Threshold: %s",
                    request.amount().toPlainString(),
                    multiplier,
                    averageAmount.toPlainString(),
                    days,
                    threshold.toPlainString()
            );
            log.info("UNUSUAL_AMOUNT rule triggered for account {}: {}", request.fromAccountId(), description);
            return RuleResult.triggered(FraudRuleType.UNUSUAL_AMOUNT, description);
        }

        return RuleResult.notTriggered(FraudRuleType.UNUSUAL_AMOUNT);
    }
}
