package kg.ademity.transaction_service.outbox.service;

import kg.ademity.transaction_service.outbox.entity.OutboxEvent;
import kg.ademity.transaction_service.outbox.entity.OutboxStatus;
import kg.ademity.transaction_service.outbox.repo.OutboxRepository;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.instrumentation.annotations.WithSpan;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxPublisher {

    private final OutboxRepository outboxRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    @Value("${outbox.publisher.max-retries:3}")
    private int maxRetries;

    @Scheduled(fixedDelayString = "${outbox.publisher.interval:1000}")
    @WithSpan("outbox.publish")
    public void publishPendingEvents() {
        List<OutboxEvent> pendingEvents = outboxRepository.findByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        Span.current().setAttribute("outbox.events.count", pendingEvents.size());

        for (OutboxEvent event : pendingEvents) {
            publishEvent(event);
        }
    }

    @Transactional
    @WithSpan("outbox.publish.event")
    public void publishEvent(OutboxEvent event) {
        Span.current().setAttribute("outbox.topic", event.getEventType());
        Span.current().setAttribute("outbox.event.id", event.getId().toString());
        try {
            kafkaTemplate.send(event.getEventType(), event.getAggregateId().toString(), event.getPayload())
                    .whenComplete((result, ex) -> {
                        if (ex == null) {
                            markSent(event);
                        } else {
                            markRetryOrFailed(event, ex.getMessage());
                        }
                    });
        } catch (Exception e) {
            log.error("Failed to publish outbox event {}: {}", event.getId(), e.getMessage());
            markRetryOrFailed(event, e.getMessage());
        }
    }

    private void markSent(OutboxEvent event) {
        event.setStatus(OutboxStatus.SENT);
        event.setSentAt(LocalDateTime.now());
        outboxRepository.save(event);
        log.debug("Outbox event {} sent to topic {}", event.getId(), event.getEventType());
    }

    private void markRetryOrFailed(OutboxEvent event, String errorMessage) {
        event.setRetryCount(event.getRetryCount() + 1);
        event.setErrorMessage(errorMessage);

        if (event.getRetryCount() >= maxRetries) {
            event.setStatus(OutboxStatus.FAILED);
            log.error("Outbox event {} failed after {} retries", event.getId(), maxRetries);
        }

        outboxRepository.save(event);
    }
}
