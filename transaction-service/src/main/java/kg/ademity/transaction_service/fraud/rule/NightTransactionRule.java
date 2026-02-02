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
 * Rule 2: NIGHT TRANSACTION
 * Triggers when transaction occurs between 02:00 and 05:00
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class NightTransactionRule implements FraudRule {

    private final FraudProperties fraudProperties;

    @Override
    public FraudRuleType getRuleType() {
        return FraudRuleType.NIGHT_TRANSACTION;
    }

    @Override
    public RuleResult evaluate(UUID fromAccountId, UUID toAccountId, BigDecimal amount, LocalDateTime timestamp) {
        int hour = timestamp.getHour();
        int nightStart = fraudProperties.getRules().getNightStartHour();
        int nightEnd = fraudProperties.getRules().getNightEndHour();

        // Check if hour is within night window (e.g., 02:00 - 04:59)
        if (hour >= nightStart && hour < nightEnd) {
            String description = String.format(
                    "Transaction at %02d:%02d falls within night hours (%02d:00-%02d:00)",
                    hour, timestamp.getMinute(), nightStart, nightEnd
            );
            log.warn("NIGHT_TRANSACTION rule triggered: {}", description);
            return RuleResult.triggered(FraudRuleType.NIGHT_TRANSACTION, description);
        }

        return RuleResult.notTriggered(FraudRuleType.NIGHT_TRANSACTION);
    }
}
