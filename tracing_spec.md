# Technical Specification: Distributed Tracing — Phase 3

## Document Info
**Stack:** Spring Boot 4.0.2, Java 21, Kafka 4.0  
**Services:** user-service, transaction-service, fraud-service, notification-service

---

## 1. Technology Stack

### Versions (актуальные на февраль 2026)

| Компонент | Версия | Примечание |
|---|---|---|
| spring-boot-starter-opentelemetry | 4.0.2 (BOM managed) | Новый unified стартер Spring Boot 4 |
| Jaeger | v2.x (jaegertracing/jaeger:2.x) | v2 — нативный OTLP, встроенный коллектор |
| OTLP protocol | HTTP port 4318 / gRPC port 4317 | Стандартный протокол |

### Что не использовать
- ❌ `spring-cloud-sleuth` — deprecated с Spring Boot 3.x, удалён в 4.x
- ❌ `micrometer-tracing-bridge-brave` + отдельный Zipkin — legacy подход
- ❌ Jaeger v1 `all-in-one` с `COLLECTOR_OTLP_ENABLED=true` — устаревший image
- ❌ Отдельный OpenTelemetry Collector контейнер — не нужен с Jaeger v2

### Архитектура трейсинга
```
[все 4 сервиса]
  OTLP HTTP (port 4318)
        ↓
   Jaeger v2
  (collector + storage + UI в одном контейнере)
        ↓
  Jaeger UI :16686
```

---

## 2. Infrastructure

### 2.1 Docker Compose — добавить Jaeger v2

**Добавить в `docker-compose.yml`:**

```yaml
jaeger:
  image: jaegertracing/jaeger:2.x  # latest v2
  container_name: jaeger
  ports:
    - "16686:16686"   # Jaeger UI
    - "4317:4317"     # OTLP gRPC receiver
    - "4318:4318"     # OTLP HTTP receiver
  networks:
    - jbank-network
```

Jaeger v2 out of the box принимает OTLP traces и предоставляет UI. Никаких дополнительных конфигурационных файлов не нужно для dev-окружения.

---

## 3. Изменения во всех 4 сервисах

### 3.1 Dependency — одинаково для всех сервисов

**В каждый `pom.xml` добавить:**

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-opentelemetry</artifactId>
</dependency>
```

Этот стартер включает: OTel API, Micrometer tracing bridge, OTLP exporter. Больше ничего не нужно — Spring Boot 4 auto-configuration всё подхватит.

### 3.2 Application YAML — одинаково для всех сервисов

**В каждый `application.yml` добавить:**

```yaml
management:
  tracing:
    sampling:
      probability: 1.0  # 100% traces в dev (в prod: 0.1)
  otlp:
    tracing:
      endpoint: http://${JAEGER_HOST:localhost}:4318/v1/traces
```

`spring.application.name` уже должен быть выставлен в каждом сервисе — это и будет service name в Jaeger UI.

### 3.3 Environment variable — docker-compose

Для каждого сервиса в docker-compose добавить:
```yaml
environment:
  JAEGER_HOST: jaeger
```

---

## 4. Что трейсится автоматически (без кода)

После добавления стартера Spring Boot 4 автоматически создаёт spans для:

- **HTTP-входящие запросы** — каждый контроллер endpoint
- **Feign-клиенты** — вызовы между сервисами (user→fraud, transaction→user, transaction→fraud)
- **Kafka producer** — публикация в outbox publisher
- **Kafka consumer** — @KafkaListener в notification-service
- **JDBC/JPA queries** — запросы к PostgreSQL
- **Spring @Async** — async методы (TransferProcessor)

traceId автоматически пробрасывается через HTTP headers (`traceparent` в W3C формате) между сервисами через Feign.

---

## 5. Кастомные spans — что добавить вручную

Автоматический трейсинг покрывает инфраструктуру, но бизнес-логику нужно аннотировать явно.

### 5.1 transaction-service — ключевые методы

**TransactionServiceImpl.initiateTransfer():**
- Добавить span с атрибутами: `transaction.id`, `transaction.amount`, `transaction.type`

**TransferProcessor.processAsync():**
- Добавить span: `transfer.processing`
- Атрибуты: `transaction.id`, `fraud.decision`, `transaction.status`
- При ошибке: записать exception в span (`span.recordException(e)`)

**OutboxPublisher.publishPendingEvents():**
- Добавить span: `outbox.publish`
- Атрибуты: `outbox.events.count`, `outbox.topic`

### 5.2 fraud-service — ключевые методы

**FraudService.checkTransaction():**
- Добавить span: `fraud.check`
- Атрибуты: `fraud.score`, `fraud.decision`, `fraud.triggered.rules`

### 5.3 notification-service — ключевые методы

**TransactionEventListener (каждый handler):**
- Атрибуты: `notification.type` (email/sms), `event.type`

### 5.4 Как аннотировать (Spring Boot 4 + OTel)

Используй аннотацию `@WithSpan` из OpenTelemetry instrumentation annotations:

```xml
<dependency>
    <groupId>io.opentelemetry.instrumentation</groupId>
    <artifactId>opentelemetry-instrumentation-annotations</artifactId>
</dependency>
```

**Ставить `@WithSpan` на методы** которые нужно трейсить как отдельные span'ы. Для добавления атрибутов использовать `@SpanAttribute` на параметрах или инжектировать `Tracer` и добавлять атрибуты программно.

---

## 6. Propagation через Kafka (важный момент)

По умолчанию traceId НЕ пробрасывается через Kafka messages автоматически. Нужно явно добавить propagation.

**Проблема:** transaction-service публикует в Kafka → notification-service читает, но это уже новый trace, не связанный с оригинальным HTTP запросом.

**Решение:** При сохранении OutboxEvent в payload включить traceId/spanId как поля, а в notification-service при чтении события создавать linked span (не child, а именно link) с reference на оригинальный trace.

**Что нужно сделать:**
1. В `TransactionEvent` DTO добавить поле `traceId: String`
2. При создании OutboxEvent в `saveToOutbox()` — записывать текущий `traceId` из `Tracer.currentSpan()`
3. В `TransactionEventListener` — при создании span добавлять link на `traceId` из события

Это позволит в Jaeger UI видеть связанные traces: "вот HTTP запрос, вот его Kafka continuation".

---

## 7. traceId в логах

По умолчанию Spring Boot 4 с OTel стартером автоматически добавляет `traceId` и `spanId` в MDC — они появятся в логах если используется стандартный Logback.

**Проверить что в `logback-spring.xml` (или default config) pattern включает:**
```
%d{HH:mm:ss.SSS} [%thread] %-5level [%X{traceId},%X{spanId}] %logger{36} - %msg%n
```

Если кастомного logback конфига нет — Spring Boot 4 с OTel стартером добавит это автоматически.

---

## 8. Environment Variables Summary

**Добавить в docker-compose для каждого сервиса:**
```yaml
JAEGER_HOST: jaeger
```

**Добавить в `.env` файл:**
```
JAEGER_HOST=jaeger
```

---

## 9. Acceptance Criteria

Phase 3 (Distributed Tracing) считается завершённой когда:

- [ ] Jaeger v2 запускается через docker-compose, UI доступен на `:16686`
- [ ] `spring-boot-starter-opentelemetry` добавлен во все 4 сервиса
- [ ] В Jaeger UI видны все 4 сервиса в списке services
- [ ] Trace для `POST /transfer` показывает полный waterfall: HTTP → Feign (user-service) → Feign (fraud-service) → async processing → Kafka publish
- [ ] Trace для Feign-вызовов между сервисами связаны (один traceId)
- [ ] Custom spans присутствуют: `transfer.processing`, `fraud.check`, `outbox.publish`
- [ ] В каждом span есть бизнес-атрибуты: `transaction.id`, `fraud.decision`, `transaction.status`
- [ ] При ошибке (insufficient funds, fraud block) span помечен как ERROR с exception
- [ ] traceId присутствует в логах каждого сервиса
- [ ] Kafka events содержат `traceId` в payload, notification-service создаёт linked span

---

## 10. Что не входит в Phase 3

- Metrics (Prometheus + Grafana) — Phase 3.2 или отдельная задача
- Centralized logging (Loki/ELK) — Phase 3.3
- Sampling strategy для production — настроить когда будет K8s
- Jaeger с persistent storage (Elasticsearch/Cassandra) — dev использует in-memory

---

## 11. Проверка результата

После реализации открыть `http://localhost:16686` и проверить:

1. **Service list** — видны: user-service, transaction-service, fraud-service, notification-service
2. **Search** — найти trace по `POST /api/transactions/transfer`
3. **Waterfall view** — видны все spans с временами
4. **Span details** — кликнуть на `fraud.check` → видеть `fraud.score`, `fraud.decision`
5. **Error trace** — попробовать transfer с недостаточным балансом → span с ERROR и stack trace

---

**END OF SPECIFICATION**