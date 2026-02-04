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
    public RuleResult evaluate(FraudCheckRequest request) {
        BigDecimal largeThreshold = fraudProperties.getRules().getLargeAmountThreshold();
        BigDecimal criticalThreshold = fraudProperties.getRules().getCriticalAmountThreshold();
        BigDecimal amount = request.amount();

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
