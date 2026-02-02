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
    public RuleResult evaluate(UUID fromAccountId, UUID toAccountId, BigDecimal amount, LocalDateTime timestamp) {
        // Increment counter and get new count (this transaction included)
        int transactionCount = velocityService.incrementAndGetCount(fromAccountId);
        int threshold = fraudProperties.getRules().getExtremeVelocityThreshold();

        if (transactionCount >= threshold) {
            String description = String.format(
                    "Account has %d transactions in the last hour (threshold: %d)",
                    transactionCount, threshold
            );
            log.warn("EXTREME_VELOCITY rule triggered for account {}: {}", fromAccountId, description);
            return RuleResult.triggered(FraudRuleType.EXTREME_VELOCITY, description);
        }

        return RuleResult.notTriggered(FraudRuleType.EXTREME_VELOCITY);
    }
}
