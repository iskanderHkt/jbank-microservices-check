package kg.ademity.fraud_service.rule;

import kg.ademity.fraud_service.config.FraudProperties;
import kg.ademity.fraud_service.dto.request.FraudCheckRequest;
import kg.ademity.fraud_service.model.FraudRuleType;
import kg.ademity.fraud_service.model.RuleResult;
import kg.ademity.fraud_service.service.VelocityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Rule 3: EXTREME VELOCITY
 * Triggers when account has >= 11 transactions in the last hour.
 *
 * This is a strong indicator of card testing fraud.
 */
@Component
@Order(1) // Execute early to increment counter before other velocity checks
@Slf4j
@RequiredArgsConstructor
public class ExtremeVelocityRule implements FraudRule {

    private final VelocityService velocityService;
    private final FraudProperties fraudProperties;

    @Override
    public FraudRuleType getRuleType() {
        return FraudRuleType.EXTREME_VELOCITY;
    }

    @Override
    public RuleResult evaluate(FraudCheckRequest request) {
        // Increment counter and get new count (this transaction included)
        int transactionCount = velocityService.incrementAndGetCount(request.fromAccountId());
        int threshold = fraudProperties.getRules().getExtremeVelocityThreshold();

        if (transactionCount >= threshold) {
            String description = String.format(
                    "Account has %d transactions in the last hour (threshold: %d)",
                    transactionCount, threshold
            );
            log.warn("EXTREME_VELOCITY rule triggered for account {}: {}", request.fromAccountId(), description);
            return RuleResult.triggered(FraudRuleType.EXTREME_VELOCITY, description);
        }

        return RuleResult.notTriggered(FraudRuleType.EXTREME_VELOCITY);
    }
}
