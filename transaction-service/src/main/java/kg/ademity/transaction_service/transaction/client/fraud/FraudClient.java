package kg.ademity.transaction_service.transaction.client.fraud;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Feign Client for fraud-service.
 * Calls fraud-service to check transactions for fraud.
 */
@FeignClient(name = "fraud-service", fallback = FraudClientFallback.class)
public interface FraudClient {

    /**
     * Check transaction for fraud.
     *
     * @param request FraudCheckRequest with transaction data
     * @return FraudCheckResponse with decision
     */
    @PostMapping("/api/fraud/check")
    FraudCheckResponse checkTransaction(@RequestBody FraudCheckRequest request);
}
