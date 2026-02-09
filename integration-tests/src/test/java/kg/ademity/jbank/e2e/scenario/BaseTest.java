package kg.ademity.jbank.e2e.scenario;

import kg.ademity.jbank.e2e.client.AccountClient;
import kg.ademity.jbank.e2e.client.FraudClient;
import kg.ademity.jbank.e2e.client.TransactionClient;
import kg.ademity.jbank.e2e.client.UserClient;
import org.junit.jupiter.api.BeforeAll;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

public abstract class BaseTest {

    protected static final Logger log = LoggerFactory.getLogger(BaseTest.class);

    protected static UserClient userClient;
    protected static AccountClient accountClient;
    protected static TransactionClient transactionClient;
    protected static FraudClient fraudClient;

    // Unique test run ID to make usernames unique
    protected static final String TEST_RUN_ID = UUID.randomUUID().toString().substring(0, 8);

    @BeforeAll
    static void initClients() {
        userClient = new UserClient();
        accountClient = new AccountClient();
        transactionClient = new TransactionClient();
        fraudClient = new FraudClient();
        log.info("Test run ID: {}", TEST_RUN_ID);
    }

    protected String uniqueUsername(String prefix) {
        return prefix + "_" + TEST_RUN_ID + "_" + System.currentTimeMillis();
    }
}
