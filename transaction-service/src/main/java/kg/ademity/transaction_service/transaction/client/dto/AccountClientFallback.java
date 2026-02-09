package kg.ademity.transaction_service.transaction.client.dto;

// AccountClientFallback.java - fallback при недоступности user-service
import kg.ademity.transaction_service.transaction.client.AccountClient;
import kg.ademity.transaction_service.transaction.dto.response.AccountLimitsResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Slf4j
public class AccountClientFallback implements AccountClient {

    @Override
    public AccountResponse getAccount(UUID accountId) {
        log.error("Fallback: user-service unavailable, cannot get account {}", accountId);
        return null;
    }

    @Override
    public boolean existsById(UUID accountId) {
        log.error("Fallback: user-service unavailable, cannot check account existence {}", accountId);
        return false;
    }

    @Override
    public boolean isActive(UUID accountId) {
        log.error("Fallback: user-service unavailable, cannot check account active status {}", accountId);
        return false;
    }

    @Override
    public DebitCreditResponse debit(UUID accountId, DebitCreditRequest request) {
        log.error("Fallback: user-service unavailable, cannot debit account {}", accountId);
        return new DebitCreditResponse(accountId, null, false, "Service unavailable");
    }

    @Override
    public DebitCreditResponse credit(UUID accountId, DebitCreditRequest request) {
        log.error("Fallback: user-service unavailable, cannot credit account {}", accountId);
        return new DebitCreditResponse(accountId, null, false, "Service unavailable");
    }

    @Override
    public AccountLimitsResponse getLimits(UUID accountId) {
        log.error("Fallback: cannot get limits for account {}", accountId);
        return null;
    }
}
