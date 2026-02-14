package kg.ademity.transaction_service.outbox.repo;

import kg.ademity.transaction_service.outbox.entity.OutboxEvent;
import kg.ademity.transaction_service.outbox.entity.OutboxStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OutboxRepository extends JpaRepository<OutboxEvent, UUID> {

    List<OutboxEvent> findByStatusOrderByCreatedAtAsc(OutboxStatus status);
}
