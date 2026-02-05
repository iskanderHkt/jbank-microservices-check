package kg.ademity.jbank.e2e.client;

import kg.ademity.jbank.e2e.config.TestConfig;
import kg.ademity.jbank.e2e.dto.FraudCheckDto;

import java.util.UUID;

public class FraudClient extends BaseClient {

    public FraudClient() {
        super(TestConfig.FRAUD_SERVICE_URL, "/api/admin/fraud");
    }

    public FraudCheckDto getByTransactionId(UUID transactionId) {
        return get("/transaction/" + transactionId, FraudCheckDto.class);
    }

    public FraudCheckDto getById(String id) {
        return get("/" + id, FraudCheckDto.class);
    }
}
