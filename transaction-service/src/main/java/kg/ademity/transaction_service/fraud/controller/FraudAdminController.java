package kg.ademity.transaction_service.fraud.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kg.ademity.transaction_service.fraud.dto.FraudCheckResponse;
import kg.ademity.transaction_service.fraud.dto.FraudStatisticsResponse;
import kg.ademity.transaction_service.fraud.dto.ReviewRequest;
import kg.ademity.transaction_service.fraud.service.FraudAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Admin controller for fraud detection management.
 * Provides endpoints for reviewing flagged transactions and viewing statistics.
 */
@RestController
@RequestMapping("/api/admin/fraud")
@RequiredArgsConstructor
@Tag(name = "Fraud Admin", description = "Admin operations for fraud detection")
public class FraudAdminController {

    private final FraudAdminService fraudAdminService;

    @GetMapping("/pending")
    @Operation(summary = "Get transactions pending manual review")
    public Page<FraudCheckResponse> getPendingReviews(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return fraudAdminService.getPendingReviews(
                PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "checkedAt")));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get fraud check by ID")
    public FraudCheckResponse getById(@PathVariable String id) {
        return fraudAdminService.getById(id);
    }

    @GetMapping("/transaction/{transactionId}")
    @Operation(summary = "Get fraud check by transaction ID")
    public FraudCheckResponse getByTransactionId(@PathVariable UUID transactionId) {
        return fraudAdminService.getByTransactionId(transactionId);
    }

    @PostMapping("/{id}/review")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Review a transaction (approve or reject)")
    public FraudCheckResponse review(
            @PathVariable String id,
            @Valid @RequestBody ReviewRequest request,
            @RequestHeader(value = "X-Admin-Username", defaultValue = "admin") String adminUsername
    ) {
        return fraudAdminService.review(id, request, adminUsername);
    }

    @GetMapping("/statistics")
    @Operation(summary = "Get fraud detection statistics for a period")
    public FraudStatisticsResponse getStatistics(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to
    ) {
        return fraudAdminService.getStatistics(from, to);
    }

    @GetMapping("/statistics/last-month")
    @Operation(summary = "Get fraud detection statistics for the last 30 days")
    public FraudStatisticsResponse getLastMonthStatistics() {
        LocalDateTime to = LocalDateTime.now();
        LocalDateTime from = to.minusDays(30);
        return fraudAdminService.getStatistics(from, to);
    }
}
