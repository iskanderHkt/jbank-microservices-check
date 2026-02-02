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
 * Rule 1: CRITICAL AMOUNT
 * Triggers when transaction amount >= 50,000
 * Risk Level: CRITICAL (10 points)
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class CriticalAmountRule implements FraudRule {

    private final FraudProperties fraudProperties;

    @Override
    public FraudRuleType getRuleType() {
        return FraudRuleType.CRITICAL_AMOUNT;
    }

    @Override
    public RuleResult evaluate(UUID fromAccountId, UUID toAccountId, BigDecimal amount, LocalDateTime timestamp) {
        BigDecimal threshold = fraudProperties.getRules().getCriticalAmountThreshold();

        if (amount.compareTo(threshold) >= 0) {
            String description = String.format(
                    "Amount %s exceeds critical threshold %s",
                    amount.toPlainString(),
                    threshold.toPlainString()
            );
            log.warn("CRITICAL_AMOUNT rule triggered: {}", description);
            return RuleResult.triggered(FraudRuleType.CRITICAL_AMOUNT, description);
        }

        return RuleResult.notTriggered(FraudRuleType.CRITICAL_AMOUNT);
    }
}
