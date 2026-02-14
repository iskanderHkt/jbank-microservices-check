package kg.ademity.notification_service.service;

import kg.ademity.notification_service.dto.TransactionEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class EmailService {

    public void sendTransactionCompleted(TransactionEvent event) {
        log.info("[EMAIL] Transaction {} completed: {} transferred from {} to {}",
                event.transactionId(), event.amount(), event.fromAccountId(), event.toAccountId());
    }

    public void sendTransactionFailed(TransactionEvent event) {
        log.info("[EMAIL] Transaction {} failed: {} from {} to {}",
                event.transactionId(), event.amount(), event.fromAccountId(), event.toAccountId());
    }

    public void sendTransactionBlocked(TransactionEvent event) {
        log.info("[EMAIL] Transaction {} blocked by fraud detection: {} from {} to {}",
                event.transactionId(), event.amount(), event.fromAccountId(), event.toAccountId());
    }
}
