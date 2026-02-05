package kg.ademity.jbank.e2e.client;

import com.fasterxml.jackson.core.type.TypeReference;
import kg.ademity.jbank.e2e.config.TestConfig;
import kg.ademity.jbank.e2e.dto.AccountDto;
import kg.ademity.jbank.e2e.dto.CreateAccountRequest;
import kg.ademity.jbank.e2e.dto.DepositRequest;
import kg.ademity.jbank.e2e.dto.WithdrawRequest;

import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;

public class AccountClient extends BaseClient {

    public AccountClient() {
        super(TestConfig.USER_SERVICE_URL, "/api/accounts");
    }

    public AccountDto createAccount(UUID userId, String accountType) {
        return post("/user/" + userId, new CreateAccountRequest(accountType, "USD"), AccountDto.class);
    }

    public AccountDto createCheckingAccount(UUID userId) {
        return createAccount(userId, "CHECKING");
    }

    public AccountDto createSavingsAccount(UUID userId) {
        return createAccount(userId, "SAVINGS");
    }

    public AccountDto getAccount(UUID accountId) {
        return get("/" + accountId, AccountDto.class);
    }

    public List<AccountDto> getUserAccounts(UUID userId) {
        return get("/user/" + userId, new TypeReference<>() {});
    }

    public AccountDto deposit(UUID accountId, BigDecimal amount) {
        return post("/" + accountId + "/deposit", new DepositRequest(amount), AccountDto.class, 200);
    }

    public AccountDto deposit(UUID accountId, double amount) {
        return deposit(accountId, BigDecimal.valueOf(amount));
    }

    public AccountDto withdraw(UUID accountId, BigDecimal amount) {
        return post("/" + accountId + "/withdraw", new WithdrawRequest(amount), AccountDto.class, 200);
    }

    public AccountDto withdraw(UUID accountId, double amount) {
        return withdraw(accountId, BigDecimal.valueOf(amount));
    }

    public HttpResponse<String> withdrawRaw(UUID accountId, BigDecimal amount) {
        return postRaw("/" + accountId + "/withdraw", new WithdrawRequest(amount));
    }

    public void deleteAccount(UUID accountId) {
        delete("/" + accountId);
    }
}
