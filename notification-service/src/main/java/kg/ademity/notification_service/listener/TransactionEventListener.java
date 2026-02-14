package kg.ademity.notification_service.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import kg.ademity.notification_service.dto.TransactionEvent;
import kg.ademity.notification_service.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class TransactionEventListener {

    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = "transaction.initiated")
    public void onTransactionInitiated(String message) {
        processEvent(message, "INITIATED");
    }

    @KafkaListener(topics = "transaction.completed")
    public void onTransactionCompleted(String message) {
        processEvent(message, "COMPLETED");
    }

    @KafkaListener(topics = "transaction.failed")
    public void onTransactionFailed(String message) {
        processEvent(message, "FAILED");
    }

    @KafkaListener(topics = "transaction.blocked")
    public void onTransactionBlocked(String message) {
        processEvent(message, "BLOCKED");
    }

    private void processEvent(String message, String eventType) {
        try {
            TransactionEvent event = objectMapper.readValue(message, TransactionEvent.class);
            log.info("Received {} event for transaction {}", eventType, event.transactionId());
            notificationService.handleTransactionEvent(event, eventType);
        } catch (Exception e) {
            log.error("Failed to process {} event: {}", eventType, e.getMessage(), e);
        }
    }
}
