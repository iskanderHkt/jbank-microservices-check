package kg.ademity.transaction_service.fraud.rule;

import kg.ademity.transaction_service.fraud.model.FraudRuleType;
import kg.ademity.transaction_service.fraud.model.RuleResult;
import kg.ademity.transaction_service.transaction.repo.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Rule 6: NEW RECIPIENT
 * Triggers when this is the first transfer to a recipient account.
 *
 * First transfers to unknown accounts are slightly riskier:
 * - If it's a fraudster, this is their only chance to get the money
 * - Legitimate users often test with small amounts first
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class NewRecipientRule implements FraudRule {

    private final TransactionRepository transactionRepository;

    @Override
    public FraudRuleType getRuleType() {
        return FraudRuleType.NEW_RECIPIENT;
    }

    @Override
    public RuleResult evaluate(UUID fromAccountId, UUID toAccountId, BigDecimal amount, LocalDateTime timestamp) {
        // Check if there have been any previous transfers to this recipient
        boolean hasPreviousTransfer = transactionRepository.existsPreviousTransfer(fromAccountId, toAccountId);

        if (!hasPreviousTransfer) {
            String description = String.format(
                    "First transfer from account %s to account %s",
                    fromAccountId, toAccountId
            );
            log.info("NEW_RECIPIENT rule triggered: {}", description);
            return RuleResult.triggered(FraudRuleType.NEW_RECIPIENT, description);
        }

        return RuleResult.notTriggered(FraudRuleType.NEW_RECIPIENT);
    }
}
