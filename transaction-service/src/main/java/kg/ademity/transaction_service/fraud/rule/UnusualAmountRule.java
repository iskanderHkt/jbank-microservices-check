package kg.ademity.transaction_service.fraud.rule;

import kg.ademity.transaction_service.fraud.config.FraudProperties;
import kg.ademity.transaction_service.fraud.model.FraudRuleType;
import kg.ademity.transaction_service.fraud.model.RuleResult;
import kg.ademity.transaction_service.transaction.repo.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Rule 8: UNUSUAL AMOUNT
 * Triggers when current amount > 3x user's average over the last 30 days.
 *
 * Each user has a spending pattern. A sudden spike may indicate:
 * - Stolen credentials being exploited
 * - Social engineering attack on the user
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class UnusualAmountRule implements FraudRule {

    private final TransactionRepository transactionRepository;
    private final FraudProperties fraudProperties;

    @Override
    public FraudRuleType getRuleType() {
        return FraudRuleType.UNUSUAL_AMOUNT;
    }

    @Override
    public RuleResult evaluate(UUID fromAccountId, UUID toAccountId, BigDecimal amount, LocalDateTime timestamp) {
        int days = fraudProperties.getRules().getUnusualAmountDays();
        int multiplier = fraudProperties.getRules().getUnusualAmountMultiplier();

        LocalDateTime since = timestamp.minusDays(days);
        BigDecimal averageAmount = transactionRepository.calculateAverageTransferAmount(fromAccountId, since);

        // If no history, skip this rule (new users shouldn't be penalized)
        if (averageAmount == null || averageAmount.compareTo(BigDecimal.ZERO) == 0) {
            log.debug("No transaction history for account {}, skipping UNUSUAL_AMOUNT check", fromAccountId);
            return RuleResult.notTriggered(FraudRuleType.UNUSUAL_AMOUNT);
        }

        BigDecimal threshold = averageAmount.multiply(BigDecimal.valueOf(multiplier));

        if (amount.compareTo(threshold) > 0) {
            String description = String.format(
                    "Amount %s exceeds %dx average (%s) over last %d days. Threshold: %s",
                    amount.toPlainString(),
                    multiplier,
                    averageAmount.toPlainString(),
                    days,
                    threshold.toPlainString()
            );
            log.info("UNUSUAL_AMOUNT rule triggered for account {}: {}", fromAccountId, description);
            return RuleResult.triggered(FraudRuleType.UNUSUAL_AMOUNT, description);
        }

        return RuleResult.notTriggered(FraudRuleType.UNUSUAL_AMOUNT);
    }
}
