package kg.ademity.notification_service.service;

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

    public void handleTransactionEvent(TransactionEvent event, String eventType) {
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
