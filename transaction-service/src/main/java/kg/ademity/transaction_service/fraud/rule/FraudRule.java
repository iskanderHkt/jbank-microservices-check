package kg.ademity.transaction_service.fraud.rule;

import kg.ademity.transaction_service.fraud.model.FraudRuleType;
import kg.ademity.transaction_service.fraud.model.RuleResult;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Interface for all fraud detection rules.
 * Each rule evaluates a transaction and returns a RuleResult.
 */
public interface FraudRule {

    /**
     * Returns the type of this rule.
     */
    FraudRuleType getRuleType();

    /**
     * Evaluates the transaction against this rule.
     *
     * @param fromAccountId Source account ID
     * @param toAccountId   Destination account ID
     * @param amount        Transaction amount
     * @param timestamp     Transaction timestamp
     * @return RuleResult with risk level and score
     */
    RuleResult evaluate(UUID fromAccountId, UUID toAccountId, BigDecimal amount, LocalDateTime timestamp);
}
