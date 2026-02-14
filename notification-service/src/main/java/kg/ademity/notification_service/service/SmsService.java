package kg.ademity.notification_service.service;

import kg.ademity.notification_service.dto.TransactionEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class SmsService {

    public void sendTransactionCompleted(TransactionEvent event) {
        log.info("[SMS] Transaction {} completed: {} transferred",
                event.transactionId(), event.amount());
    }

    public void sendTransactionFailed(TransactionEvent event) {
        log.info("[SMS] Transaction {} failed: {} not transferred",
                event.transactionId(), event.amount());
    }

    public void sendTransactionBlocked(TransactionEvent event) {
        log.info("[SMS] Transaction {} blocked: suspicious activity detected",
                event.transactionId());
    }
}
