package kg.ademity.jbank.e2e.scenario;

import kg.ademity.jbank.e2e.dto.AccountDto;
import kg.ademity.jbank.e2e.dto.UserDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Account Service E2E Tests")
class AccountFlowTest extends BaseTest {

    private UserDto testUser;

    @BeforeEach
    void setUp() {
        testUser = userClient.createUser(uniqueUsername("account_test"));
        log.info("Created test user: {}", testUser.id());
    }

    @Test
    @DisplayName("Should create checking account for user")
    void createCheckingAccount_shouldSucceed() {
        // When
        AccountDto account = accountClient.createCheckingAccount(testUser.id());

        // Then
        assertThat(account).isNotNull();
        assertThat(account.id()).isNotNull();
        assertThat(account.userId()).isEqualTo(testUser.id());
        assertThat(account.accountType()).isEqualTo("CHECKING");
        assertThat(account.balance()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(account.currency()).isEqualTo("USD");
        assertThat(account.isActive()).isTrue();
        assertThat(account.accountNumber()).isNotBlank();

        log.info("Created account: {} with number: {}", account.id(), account.accountNumber());
    }

    @Test
    @DisplayName("Should create savings account for user")
    void createSavingsAccount_shouldSucceed() {
        // When
        AccountDto account = accountClient.createSavingsAccount(testUser.id());

        // Then
        assertThat(account.accountType()).isEqualTo("SAVINGS");
        log.info("Created savings account: {}", account.accountNumber());
    }

    @Test
    @DisplayName("Should deposit money to account")
    void deposit_shouldIncreaseBalance() {
        // Given
        AccountDto account = accountClient.createCheckingAccount(testUser.id());
        BigDecimal depositAmount = new BigDecimal("1000.00");

        // When
        AccountDto updatedAccount = accountClient.deposit(account.id(), depositAmount);

        // Then
        assertThat(updatedAccount.balance()).isEqualByComparingTo(depositAmount);

        log.info("Deposited {} to account {}, new balance: {}",
                depositAmount, account.accountNumber(), updatedAccount.balance());
    }

    @Test
    @DisplayName("Should withdraw money from account")
    void withdraw_shouldDecreaseBalance() {
        // Given
        AccountDto account = accountClient.createCheckingAccount(testUser.id());
        accountClient.deposit(account.id(), 1000.00);

        // When
        AccountDto updatedAccount = accountClient.withdraw(account.id(), 300.00);

        // Then
        assertThat(updatedAccount.balance()).isEqualByComparingTo(new BigDecimal("700.00"));

        log.info("Withdrew 300 from account {}, new balance: {}",
                account.accountNumber(), updatedAccount.balance());
    }

    @Test
    @DisplayName("Should fail withdrawal with insufficient funds")
    void withdraw_insufficientFunds_shouldFail() {
        // Given
        AccountDto account = accountClient.createCheckingAccount(testUser.id());
        accountClient.deposit(account.id(), 100.00);

        // When
        var response = accountClient.withdrawRaw(account.id(), new BigDecimal("500.00"));

        // Then
        assertThat(response.statusCode()).isEqualTo(400);
        log.info("Withdrawal correctly rejected: {}", response.body());
    }

    @Test
    @DisplayName("Should get all user accounts")
    void getUserAccounts_shouldReturnAllAccounts() {
        // Given
        accountClient.createCheckingAccount(testUser.id());
        accountClient.createSavingsAccount(testUser.id());

        // When
        List<AccountDto> accounts = accountClient.getUserAccounts(testUser.id());

        // Then
        assertThat(accounts).hasSize(2);
        assertThat(accounts)
                .extracting(AccountDto::accountType)
                .containsExactlyInAnyOrder("CHECKING", "SAVINGS");

        log.info("User {} has {} accounts", testUser.id(), accounts.size());
    }

    @Test
    @DisplayName("Should get account by ID")
    void getAccount_shouldReturnAccount() {
        // Given
        AccountDto created = accountClient.createCheckingAccount(testUser.id());
        accountClient.deposit(created.id(), 500.00);

        // When
        AccountDto fetched = accountClient.getAccount(created.id());

        // Then
        assertThat(fetched.id()).isEqualTo(created.id());
        assertThat(fetched.balance()).isEqualByComparingTo(new BigDecimal("500.00"));
    }
}
