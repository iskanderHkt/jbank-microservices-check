package kg.ademity.transaction_service.transaction.client;

import kg.ademity.transaction_service.transaction.client.dto.AccountClientFallback;
import kg.ademity.transaction_service.transaction.client.dto.AccountResponse;
import kg.ademity.transaction_service.transaction.client.dto.DebitCreditRequest;
import kg.ademity.transaction_service.transaction.client.dto.DebitCreditResponse;
import kg.ademity.transaction_service.transaction.dto.response.AccountLimitsResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Feign Client для вызовов user-service.
 * Заменяет прямые обращения к AccountRepository.
 */
@FeignClient(name = "user-service", fallback = AccountClientFallback.class)
public interface AccountClient {

    @GetMapping("/api/accounts/{accountId}")
    AccountResponse getAccount(@PathVariable UUID accountId);

    @GetMapping("/api/accounts/{accountId}/exists")
    boolean existsById(@PathVariable UUID accountId);

    @GetMapping("/api/accounts/{accountId}/active")
    boolean isActive(@PathVariable UUID accountId);

    /**
     * Атомарное списание денег со счёта.
     */
    @PostMapping("/api/accounts/{accountId}/debit")
    DebitCreditResponse debit(
            @PathVariable UUID accountId,
            @RequestBody DebitCreditRequest request);

    /**
     * Атомарное пополнение счёта.
     */
    @PostMapping("/api/accounts/{accountId}/credit")
    DebitCreditResponse credit(
            @PathVariable UUID accountId,
            @RequestBody DebitCreditRequest request);

    /**
     * Получение лимитов для счета
     */
    @GetMapping("/api/accounts/{accountId}/limits")
    AccountLimitsResponse getLimits(@PathVariable UUID accountId);
}