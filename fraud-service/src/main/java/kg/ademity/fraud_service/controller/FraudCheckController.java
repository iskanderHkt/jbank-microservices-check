package kg.ademity.fraud_service.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kg.ademity.fraud_service.dto.request.FraudCheckRequest;
import kg.ademity.fraud_service.dto.response.FraudCheckResponse;
import kg.ademity.fraud_service.model.FraudCheckResult;
import kg.ademity.fraud_service.service.FraudDetectionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * Controller for fraud check API.
 * Called by transaction-service to check transactions for fraud.
 */
@RestController
@RequestMapping("/api/fraud")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Fraud Check", description = "Fraud detection API for transaction-service")
public class FraudCheckController {

    private final FraudDetectionService fraudDetectionService;

    /**
     * Check a transaction for fraud.
     *
     * @param request FraudCheckRequest containing transaction data
     * @return FraudCheckResponse with decision and triggered rules
     */
    @PostMapping("/check")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Check transaction for fraud",
            description = "Evaluates transaction against all fraud rules and returns decision (APPROVED, MANUAL_REVIEW, or BLOCKED)")
    public FraudCheckResponse checkTransaction(@Valid @RequestBody FraudCheckRequest request) {
        log.info("Received fraud check request for transaction: {}", request.transactionId());

        FraudCheckResult result = fraudDetectionService.checkTransaction(request);

        log.info("Fraud check completed: {} -> {}", request.transactionId(), result.decision());

        return FraudCheckResponse.from(result);
    }
}
