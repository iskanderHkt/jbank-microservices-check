package kg.ademity.transaction_service.fraud.rule;

import kg.ademity.transaction_service.fraud.config.FraudProperties;
import kg.ademity.transaction_service.fraud.model.FraudRuleType;
import kg.ademity.transaction_service.fraud.model.RuleResult;
import kg.ademity.transaction_service.fraud.service.VelocityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Rule 4: HIGH VELOCITY
 * Triggers when account has 6-10 transactions in the last hour.
 *
 * Note: If count >= 11, EXTREME_VELOCITY triggers instead (mutually exclusive).
 */
@Component
@Order(2) // Execute after ExtremeVelocityRule which increments the counter
@Slf4j
@RequiredArgsConstructor
public class HighVelocityRule implements FraudRule {

    private final VelocityService velocityService;
    private final FraudProperties fraudProperties;

    @Override
    public FraudRuleType getRuleType() {
        return FraudRuleType.HIGH_VELOCITY;
    }

    @Override
    public RuleResult evaluate(UUID fromAccountId, UUID toAccountId, BigDecimal amount, LocalDateTime timestamp) {
        // Get current count (already incremented by ExtremeVelocityRule)
        int transactionCount = velocityService.getCurrentCount(fromAccountId);
        int highThreshold = fraudProperties.getRules().getHighVelocityThreshold();
        int extremeThreshold = fraudProperties.getRules().getExtremeVelocityThreshold();

        // Only trigger if in HIGH range (6-10), not EXTREME range (>=11)
        if (transactionCount >= highThreshold && transactionCount < extremeThreshold) {
            String description = String.format(
                    "Account has %d transactions in the last hour (high activity: %d-%d)",
                    transactionCount, highThreshold, extremeThreshold - 1
            );
            log.warn("HIGH_VELOCITY rule triggered for account {}: {}", fromAccountId, description);
            return RuleResult.triggered(FraudRuleType.HIGH_VELOCITY, description);
        }

        return RuleResult.notTriggered(FraudRuleType.HIGH_VELOCITY);
    }
}
