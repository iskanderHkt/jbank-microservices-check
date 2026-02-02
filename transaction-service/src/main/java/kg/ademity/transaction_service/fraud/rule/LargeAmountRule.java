package kg.ademity.transaction_service.fraud.rule;

import kg.ademity.transaction_service.fraud.config.FraudProperties;
import kg.ademity.transaction_service.fraud.model.FraudRuleType;
import kg.ademity.transaction_service.fraud.model.RuleResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Rule 7: LARGE AMOUNT
 * Triggers when 10,000 <= amount < 50,000.
 *
 * Large but not critical amounts deserve attention but aren't
 * immediately suspicious on their own.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class LargeAmountRule implements FraudRule {

    private final FraudProperties fraudProperties;

    @Override
    public FraudRuleType getRuleType() {
        return FraudRuleType.LARGE_AMOUNT;
    }

    @Override
    public RuleResult evaluate(UUID fromAccountId, UUID toAccountId, BigDecimal amount, LocalDateTime timestamp) {
        BigDecimal largeThreshold = fraudProperties.getRules().getLargeAmountThreshold();
        BigDecimal criticalThreshold = fraudProperties.getRules().getCriticalAmountThreshold();

        // Large but not critical: 10,000 <= amount < 50,000
        if (amount.compareTo(largeThreshold) >= 0 && amount.compareTo(criticalThreshold) < 0) {
            String description = String.format(
                    "Large amount %s is between %s and %s",
                    amount.toPlainString(),
                    largeThreshold.toPlainString(),
                    criticalThreshold.toPlainString()
            );
            log.info("LARGE_AMOUNT rule triggered: {}", description);
            return RuleResult.triggered(FraudRuleType.LARGE_AMOUNT, description);
        }

        return RuleResult.notTriggered(FraudRuleType.LARGE_AMOUNT);
    }
}
