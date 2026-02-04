package kg.ademity.fraud_service.rule;

import kg.ademity.fraud_service.dto.request.FraudCheckRequest;
import kg.ademity.fraud_service.model.FraudRuleType;
import kg.ademity.fraud_service.model.RuleResult;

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
     * @param request FraudCheckRequest containing all transaction data
     * @return RuleResult with risk level and score
     */
    RuleResult evaluate(FraudCheckRequest request);
}
