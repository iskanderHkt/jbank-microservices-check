package kg.ademity.fraud_service.rule;

import kg.ademity.fraud_service.dto.request.FraudCheckRequest;
import kg.ademity.fraud_service.model.FraudRuleType;
import kg.ademity.fraud_service.model.RuleResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Rule 6: NEW RECIPIENT
 * Triggers when this is the first transfer to a recipient account.
 *
 * First transfers to unknown accounts are slightly riskier:
 * - If it's a fraudster, this is their only chance to get the money
 * - Legitimate users often test with small amounts first
 *
 * NOTE: The isNewRecipient flag is pre-computed by transaction-service
 * since it has access to the TransactionRepository.
 */
@Component
@Slf4j
public class NewRecipientRule implements FraudRule {

    @Override
    public FraudRuleType getRuleType() {
        return FraudRuleType.NEW_RECIPIENT;
    }

    @Override
    public RuleResult evaluate(FraudCheckRequest request) {
        // The isNewRecipient flag is computed by transaction-service
        // and passed in the request
        if (request.isNewRecipient()) {
            String description = String.format(
                    "First transfer from account %s to account %s",
                    request.fromAccountId(), request.toAccountId()
            );
            log.info("NEW_RECIPIENT rule triggered: {}", description);
            return RuleResult.triggered(FraudRuleType.NEW_RECIPIENT, description);
        }

        return RuleResult.notTriggered(FraudRuleType.NEW_RECIPIENT);
    }
}
