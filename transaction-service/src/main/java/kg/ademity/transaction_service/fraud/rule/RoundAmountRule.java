package kg.ademity.transaction_service.fraud.rule;

import kg.ademity.transaction_service.fraud.model.FraudRuleType;
import kg.ademity.transaction_service.fraud.model.RuleResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Rule 5: ROUND AMOUNT
 * Triggers when transaction amount is divisible by 1000 (e.g., 5000, 10000, 15000).
 *
 * Fraudsters often use round numbers for psychological convenience.
 * Legitimate users more often transfer exact amounts (4850, 12300, etc.).
 */
@Component
@Slf4j
public class RoundAmountRule implements FraudRule {

    private static final BigDecimal THOUSAND = new BigDecimal("1000");

    @Override
    public FraudRuleType getRuleType() {
        return FraudRuleType.ROUND_AMOUNT;
    }

    @Override
    public RuleResult evaluate(UUID fromAccountId, UUID toAccountId, BigDecimal amount, LocalDateTime timestamp) {
        // Check if amount is divisible by 1000 with no remainder
        // Also check that amount is >= 1000 (small amounts like 0 shouldn't trigger)
        if (amount.compareTo(THOUSAND) >= 0 &&
            amount.remainder(THOUSAND).compareTo(BigDecimal.ZERO) == 0) {

            String description = String.format(
                    "Round amount detected: %s is divisible by 1000",
                    amount.toPlainString()
            );
            log.info("ROUND_AMOUNT rule triggered: {}", description);
            return RuleResult.triggered(FraudRuleType.ROUND_AMOUNT, description);
        }

        return RuleResult.notTriggered(FraudRuleType.ROUND_AMOUNT);
    }
}
