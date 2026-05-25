package kg.ademity.notification_service.service;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.instrumentation.annotations.WithSpan;
import kg.ademity.notification_service.dto.TransactionEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final EmailService emailService;
    private final SmsService smsService;

    @WithSpan("notification.handle")
    public void handleTransactionEvent(TransactionEvent event, String eventType) {
        Span.current().setAttribute("event.type", eventType);
        Span.current().setAttribute("transaction.id", event.transactionId().toString());
        switch (eventType) {
            case "COMPLETED" -> {
                emailService.sendTransactionCompleted(event);
                smsService.sendTransactionCompleted(event);
            }
            case "FAILED" -> {
                emailService.sendTransactionFailed(event);
                smsService.sendTransactionFailed(event);
            }
            case "BLOCKED" -> {
                emailService.sendTransactionBlocked(event);
                smsService.sendTransactionBlocked(event);
            }
            case "INITIATED" -> {
                log.info("Transaction {} initiated, awaiting processing", event.transactionId());
            }
            default -> log.warn("Unknown event type: {}", eventType);
        }
    }
}
