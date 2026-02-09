# Feature 1: User Limits — Пошаговый план реализации

## Карта затрагиваемых компонентов

```
┌─────────────────────────────────────────────────────────────────────────┐
│                         FEATURE: USER LIMITS                            │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                         │
│  user-service (хранение лимитов)          transaction-service           │
│  ┌───────────────────────────┐            (проверка лимитов)            │
│  │ account_limits (NEW)      │            ┌──────────────────────┐      │
│  │  - account_id FK          │◄──Feign────│ AccountClient        │      │
│  │  - single_tx_limit        │  GET       │  + getLimits()       │      │
│  │  - daily_limit            │  /limits   │                      │      │
│  │  - currency               │            │ LimitCheckService    │      │
│  └───────────┬───────────────┘            │  (NEW)               │      │
│              │                            └──────────┬───────────┘      │
│  AccountService.create()                             │                  │
│    └── auto-create defaults                          ▼                  │
│                                           ┌──────────────────────┐      │
│  AccountLimitsController (NEW)            │ Redis (daily counter)│      │
│    GET  /api/accounts/{id}/limits         │ Key: limits:daily:   │      │
│    PUT  /api/accounts/{id}/limits         │   {accountId}:       │      │
│                                           │   {YYYY-MM-DD}       │      │
│                                           │ TTL: до полуночи     │      │
│                                           └──────────────────────┘      │
│                                                                         │
│  Проверка в transfer() и withdraw():                                    │
│    1. Feign → GET /limits                                               │
│    2. amount <= single_tx_limit?                                        │
│    3. Redis GET dailySpent + amount <= daily_limit?                     │
│    4. ... выполняем транзакцию ...                                      │
│    5. Redis INCRBY dailySpent (ПОСЛЕ успеха)                            │
│                                                                         │
│  Deposit — НЕ проверяет лимиты                                          │
└─────────────────────────────────────────────────────────────────────────┘
```

---

## Порядок шагов

### Шаг 1. Liquibase миграция `v1.4.0` (user-service)

**Файл:** `user-service/src/main/resources/db/changelog/changes/v1.4.0-create-account-limits-table.sql`

```sql
--liquibase formatted sql
--changeset ademity:1.4.0-create-account-limits-table

CREATE TABLE account_limits (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id  UUID NOT NULL UNIQUE REFERENCES accounts(id) ON DELETE CASCADE,
    single_tx_limit DECIMAL(19, 2) NOT NULL DEFAULT 10000.00,
    daily_limit     DECIMAL(19, 2) NOT NULL DEFAULT 50000.00,
    currency        VARCHAR(3)     NOT NULL DEFAULT 'USD',
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP
);

CREATE INDEX idx_account_limits_account_id ON account_limits(account_id);
```

**Зарегистрировать в:** `user-service/src/main/resources/db/changelog/db.changelog-master.yaml`
```yaml
- include:
    file: db/changelog/changes/v1.4.0-create-account-limits-table.sql
```

**Критичное:**
- `account_id UNIQUE` — один набор лимитов на аккаунт
- `ON DELETE CASCADE` — удаление аккаунта чистит лимиты
- Дефолты в DDL совпадают со спекой: single=10000, daily=50000

---

### Шаг 2. Entity `AccountLimits` (user-service)

**Файл:** `user-service/src/main/java/kg/ademity/user_service/account/entity/AccountLimits.java`

```java
@Entity
@Table(name = "account_limits")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AccountLimits {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false, unique = true)
    private Account account;

    @Column(name = "single_tx_limit", nullable = false, precision = 19, scale = 2)
    @Builder.Default
    private BigDecimal singleTxLimit = new BigDecimal("10000.00");

    @Column(name = "daily_limit", nullable = false, precision = 19, scale = 2)
    @Builder.Default
    private BigDecimal dailyLimit = new BigDecimal("50000.00");

    @Column(length = 3, nullable = false)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() { createdAt = LocalDateTime.now(); }

    @PreUpdate
    protected void onUpdate() { updatedAt = LocalDateTime.now(); }
}
```

**Важно:** Не добавлять связь в `Account` entity (чтобы не трогать существующий код/маппинг). Использовать `@OneToOne` только на стороне `AccountLimits`.

---

### Шаг 3. Repository `AccountLimitsRepository` (user-service)

**Файл:** `user-service/src/main/java/kg/ademity/user_service/account/repo/AccountLimitsRepository.java`

```java
public interface AccountLimitsRepository extends JpaRepository<AccountLimits, UUID> {
    Optional<AccountLimits> findByAccountId(UUID accountId);
}
```

Минималистично. Больше ничего не нужно.

---

### Шаг 4. DTOs для лимитов (user-service)

**Request:** `account/dto/request/AccountLimitsUpdateRequest.java`
```java
public record AccountLimitsUpdateRequest(
    @NotNull @DecimalMin("0.01") BigDecimal singleTxLimit,
    @NotNull @DecimalMin("0.01") BigDecimal dailyLimit
) {}
```

**Response:** `account/dto/response/AccountLimitsResponse.java`
```java
public record AccountLimitsResponse(
    UUID accountId,
    BigDecimal singleTxLimit,
    BigDecimal dailyLimit,
    String currency
) {}
```

---

### Шаг 5. Сервисная логика лимитов (user-service)

**Где:** добавить методы прямо в существующий `AccountService.java`

Три метода:

```java
// 1. Получить лимиты аккаунта
public AccountLimitsResponse getLimits(UUID accountId) {
    AccountLimits limits = accountLimitsRepository.findByAccountId(accountId)
        .orElseThrow(() -> new EntityNotFoundException("Limits not found for account: " + accountId));
    return new AccountLimitsResponse(accountId, limits.getSingleTxLimit(), limits.getDailyLimit(), limits.getCurrency());
}

// 2. Обновить лимиты аккаунта
@Transactional
public AccountLimitsResponse updateLimits(UUID accountId, AccountLimitsUpdateRequest request) {
    AccountLimits limits = accountLimitsRepository.findByAccountId(accountId)
        .orElseThrow(() -> new EntityNotFoundException("Limits not found for account: " + accountId));
    limits.setSingleTxLimit(request.singleTxLimit());
    limits.setDailyLimit(request.dailyLimit());
    accountLimitsRepository.save(limits);
    return new AccountLimitsResponse(accountId, limits.getSingleTxLimit(), limits.getDailyLimit(), limits.getCurrency());
}

// 3. Создать дефолтные лимиты (вызывается из create())
private void createDefaultLimits(Account account) {
    AccountLimits limits = AccountLimits.builder()
        .account(account)
        .singleTxLimit(new BigDecimal("10000.00"))
        .dailyLimit(new BigDecimal("50000.00"))
        .currency(account.getCurrency())
        .build();
    accountLimitsRepository.save(limits);
}
```

**Модификация `AccountService.create()`:**
```java
// В конце метода create(), после Account saved = accountRepository.save(account):
createDefaultLimits(saved);   // <-- добавить эту строку
```

**Внедрить зависимость:** добавить `AccountLimitsRepository` в конструктор `AccountService`.

---

### Шаг 6. Эндпоинты лимитов (user-service)

**Где:** добавить в существующий `AccountController.java`

```java
@GetMapping("/{accountId}/limits")
public ResponseEntity<AccountLimitsResponse> getLimits(@PathVariable UUID accountId) {
    return ResponseEntity.ok(accountService.getLimits(accountId));
}

@PutMapping("/{accountId}/limits")
public ResponseEntity<AccountLimitsResponse> updateLimits(
        @PathVariable UUID accountId,
        @Valid @RequestBody AccountLimitsUpdateRequest request) {
    return ResponseEntity.ok(accountService.updateLimits(accountId, request));
}
```

---

### Шаг 7. Проверка user-service

На этом этапе user-service полностью готов. Можно:
1. Запустить сервис
2. Создать пользователя + аккаунт
3. Проверить `GET /api/accounts/{id}/limits` — должны вернуться дефолтные лимиты
4. Проверить `PUT /api/accounts/{id}/limits` — обновление работает

---

### Шаг 8. Добавить Redis в transaction-service

**8a. pom.xml** — добавить зависимость:
```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-data-redis</artifactId>
</dependency>
```

**8b. application.yaml** — добавить конфигурацию Redis:
```yaml
spring:
  data:
    redis:
      host: ${REDIS_HOST:localhost}
      port: ${REDIS_PORT:6379}
      timeout: 2000ms
```

**8c. RedisConfig.java** — создать конфигурацию (скопировать паттерн из fraud-service):

**Файл:** `transaction-service/src/main/java/kg/ademity/transaction_service/config/RedisConfig.java`

```java
@Configuration
public class RedisConfig {
    @Bean
    public RedisTemplate<String, String> redisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, String> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        template.setKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(new StringRedisSerializer());
        return template;
    }
}
```

**8d. docker-compose.yml** — добавить env vars в `transaction-service`:
```yaml
transaction-service:
  environment:
    # ... existing vars ...
    REDIS_HOST: redis
    REDIS_PORT: 6379
  depends_on:
    # ... existing deps ...
    redis:
      condition: service_healthy
```

---

### Шаг 9. Feign-метод для получения лимитов (transaction-service)

**9a. DTO для ответа лимитов:**

**Файл:** `transaction-service/.../client/dto/AccountLimitsResponse.java`

```java
public record AccountLimitsResponse(
    UUID accountId,
    BigDecimal singleTxLimit,
    BigDecimal dailyLimit,
    String currency
) {}
```

**9b. Добавить метод в `AccountClient.java`:**
```java
@GetMapping("/api/accounts/{accountId}/limits")
AccountLimitsResponse getLimits(@PathVariable UUID accountId);
```

**9c. Добавить fallback в `AccountClientFallback.java`:**
```java
@Override
public AccountLimitsResponse getLimits(UUID accountId) {
    log.error("Fallback: cannot get limits for account {}", accountId);
    // Fail-safe: возвращаем null, в сервисе обработаем
    return null;
}
```

---

### Шаг 10. DailyLimitTracker — Redis-сервис (transaction-service)

**Файл:** `transaction-service/src/main/java/kg/ademity/transaction_service/transaction/service/DailyLimitTracker.java`

```java
@Service
@RequiredArgsConstructor
@Slf4j
public class DailyLimitTracker {

    private static final String KEY_PREFIX = "limits:daily:";
    private final RedisTemplate<String, String> redisTemplate;

    /**
     * Получить сумму потраченного за сегодня.
     */
    public BigDecimal getDailySpent(UUID accountId) {
        String key = buildKey(accountId);
        String value = redisTemplate.opsForValue().get(key);
        return value != null ? new BigDecimal(value) : BigDecimal.ZERO;
    }

    /**
     * Увеличить дневной счётчик ПОСЛЕ успешной транзакции.
     */
    public void increment(UUID accountId, BigDecimal amount) {
        String key = buildKey(accountId);
        // Используем строковый increment через Lua или opsForValue
        // Проще: get + set с проверкой
        String current = redisTemplate.opsForValue().get(key);
        BigDecimal newValue = (current != null ? new BigDecimal(current) : BigDecimal.ZERO).add(amount);

        // Вычислить TTL до конца дня
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime endOfDay = now.toLocalDate().plusDays(1).atStartOfDay();
        Duration ttl = Duration.between(now, endOfDay);

        redisTemplate.opsForValue().set(key, newValue.toPlainString(), ttl);
        log.debug("Daily spent for account {}: {} (TTL: {}s)", accountId, newValue, ttl.getSeconds());
    }

    private String buildKey(UUID accountId) {
        String today = LocalDate.now().toString(); // YYYY-MM-DD
        return KEY_PREFIX + accountId + ":" + today;
    }
}
```

**Внимание по конкурентности:** В высоконагруженной системе нужен Lua-скрипт для атомарного increment. Для текущего MVP строковый get+set достаточен — транзакции идут через Feign последовательно. Если захочешь сделать атомарно, можно использовать `INCRBYFLOAT` через `redisTemplate.opsForValue().increment(key, amount.doubleValue())`, но у double есть проблемы с точностью. Решение на будущее — Lua.

---

### Шаг 11. Исключения для лимитов (transaction-service)

**Файл:** `transaction-service/.../exception/LimitExceededException.java`
```java
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class LimitExceededException extends RuntimeException {
    public LimitExceededException(UUID accountId, BigDecimal amount, BigDecimal limit) {
        super(String.format(
            "Transaction amount %s exceeds single transaction limit %s for account %s",
            amount, limit, accountId));
    }
}
```

**Файл:** `transaction-service/.../exception/DailyLimitExceededException.java`
```java
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class DailyLimitExceededException extends RuntimeException {
    public DailyLimitExceededException(UUID accountId, BigDecimal dailySpent, BigDecimal amount, BigDecimal dailyLimit) {
        super(String.format(
            "Daily limit exceeded for account %s: spent today %s + requested %s > limit %s",
            accountId, dailySpent, amount, dailyLimit));
    }
}
```

**Добавить обработку в `TransactionControllerAdvice.java`:**
```java
@ExceptionHandler(LimitExceededException.class)
@ResponseStatus(HttpStatus.BAD_REQUEST)
public ErrorResponse handleLimitExceeded(LimitExceededException e) {
    return new ErrorResponse(400, e.getMessage(), LocalDateTime.now());
}

@ExceptionHandler(DailyLimitExceededException.class)
@ResponseStatus(HttpStatus.BAD_REQUEST)
public ErrorResponse handleDailyLimitExceeded(DailyLimitExceededException e) {
    return new ErrorResponse(400, e.getMessage(), LocalDateTime.now());
}
```

---

### Шаг 12. Встроить проверку лимитов в `TransactionServiceImpl`

**Это самый критичный шаг.** Нужно модифицировать два метода: `transfer()` и `withdraw()`.

**12a. Внедрить зависимости:**
```java
private final DailyLimitTracker dailyLimitTracker;
// AccountClient уже есть
```

**12b. Приватный метод проверки лимитов:**
```java
private void checkLimits(UUID accountId, BigDecimal amount) {
    AccountLimitsResponse limits = accountClient.getLimits(accountId);
    if (limits == null) {
        log.warn("Could not fetch limits for account {}, skipping limit check", accountId);
        return; // fail-open если user-service недоступен
    }

    // 1. Проверка single_tx_limit
    if (amount.compareTo(limits.singleTxLimit()) > 0) {
        throw new LimitExceededException(accountId, amount, limits.singleTxLimit());
    }

    // 2. Проверка daily_limit
    BigDecimal dailySpent = dailyLimitTracker.getDailySpent(accountId);
    if (dailySpent.add(amount).compareTo(limits.dailyLimit()) > 0) {
        throw new DailyLimitExceededException(accountId, dailySpent, amount, limits.dailyLimit());
    }
}
```

**12c. Модификация `transfer()`:**

Вставить вызов `checkLimits()` **после валидации аккаунтов и ДО fraud check**:

```java
// ... existing validation (accounts exist, active, not same) ...

// >>> NEW: Check limits
checkLimits(request.fromAccountId(), request.amount());

// ... existing fraud check ...
// ... existing debit/credit ...
// ... existing save transaction ...

// >>> NEW: Increment daily counter AFTER successful transaction
dailyLimitTracker.increment(request.fromAccountId(), request.amount());

return transactionMapper.toResponse(saved);
```

**12d. Модификация `withdraw()`:**

```java
// ... existing validation ...

// >>> NEW: Check limits
checkLimits(request.fromAccountId(), request.amount());

// ... existing debit ...
// ... existing save ...

// >>> NEW: Increment daily counter AFTER success
dailyLimitTracker.increment(request.fromAccountId(), request.amount());

return transactionMapper.toResponse(saved);
```

**12e. `deposit()` — НЕ трогаем.** Никаких проверок лимитов для депозитов.

---

### Шаг 13. Проверка transaction-service

Ручной smoke test:
1. Создать пользователя + аккаунт (через user-service)
2. Депозит 100,000 (лимиты не должны мешать)
3. Transfer 5,000 — OK
4. Transfer 15,000 — FAIL (single_tx_limit = 10,000)
5. 5 трансферов по 9,000 = 45,000 — OK
6. Ещё один трансфер 9,000 — FAIL (daily_limit = 50,000, spent = 45,000 + 9,000 > 50,000)

---

### Шаг 14. Интеграционные тесты

**Файл:** `integration-tests/src/test/java/kg/ademity/jbank/e2e/scenario/UserLimitsIT.java`

Тесты:

| # | Тест | Ожидание |
|---|------|----------|
| 1 | Создать аккаунт → GET limits | Дефолтные лимиты (10000/50000) |
| 2 | Transfer amount > single_tx_limit | 400 Bad Request |
| 3 | Transfer amount = single_tx_limit | OK (граничное значение) |
| 4 | Несколько трансферов суммарно > daily_limit | 400 на последнем |
| 5 | Deposit любой суммы | OK, лимиты не проверяются |
| 6 | Withdraw > single_tx_limit | 400 |
| 7 | PUT /limits с новыми значениями → transfer с новым лимитом | OK |

**Дополнительные DTO для тестов:**

**Файл:** `integration-tests/src/test/java/kg/ademity/jbank/e2e/dto/AccountLimitsDto.java`
```java
public record AccountLimitsDto(
    UUID accountId,
    BigDecimal singleTxLimit,
    BigDecimal dailyLimit,
    String currency
) {}
```

**Методы в `AccountClient` (integration-tests):**
```java
public AccountLimitsDto getLimits(UUID accountId) {
    return get("/" + accountId + "/limits", AccountLimitsDto.class);
}

public AccountLimitsDto updateLimits(UUID accountId, BigDecimal singleTxLimit, BigDecimal dailyLimit) {
    return put("/" + accountId + "/limits",
        new UpdateLimitsRequest(singleTxLimit, dailyLimit),
        AccountLimitsDto.class);
}
```

> **Нюанс:** в `BaseClient` нет метода `put()`. Нужно добавить по аналогии с `post()`.

---

## Чеклист Acceptance Criteria

После всех шагов проверяем:

- [ ] Перевод на сумму > single_tx_limit → 400 с понятным сообщением
- [ ] Несколько переводов, суммарно > daily_limit → 400
- [ ] Дневной счётчик сбрасывается в полночь (TTL)
- [ ] Deposit НЕ проверяет лимиты (только transfer и withdraw)
- [ ] Дефолтные лимиты создаются автоматически с аккаунтом

---

## Подводные камни и на что обратить внимание

### 1. Порядок вызовов в transfer()
```
validate accounts → checkLimits → fraud check → debit → credit → save → increment daily
```
Лимиты проверяются ДО fraud check, чтобы не нагружать fraud-service лишними запросами. Инкремент Redis — ПОСЛЕ успешной транзакции, чтобы откатанные транзакции не считались.

### 2. Fail-open стратегия
Если Feign-вызов `getLimits()` упал (user-service недоступен) — пропускаем проверку. Это consistent с существующей стратегией проекта (fraud fallback тоже APPROVED).

### 3. Redis TTL
TTL считаем как `Duration.between(now, endOfDay)`. Ключ `limits:daily:{accountId}:{YYYY-MM-DD}` — включает дату, так что даже если TTL чуть задержится, следующий день получит новый ключ.

### 4. BigDecimal в Redis
Храним как String (`toPlainString()`), читаем как `new BigDecimal(value)`. Не используем double — потеря точности в банковских операциях недопустима.

### 5. Конкурентность daily counter
Текущий подход (get → compute → set) НЕ атомарный. Для MVP это ОК — реальная конкурентность на одном аккаунте маловероятна (один пользователь). Если понадобится — заменить на Lua-скрипт.

### 6. Не трогать Account entity
Лимиты — отдельная таблица, отдельная entity. Не добавлять `@OneToOne` в `Account`, чтобы не сломать существующий маппинг и `AccountMapper`.

### 7. Currency в лимитах
Спека говорит `currency` в `account_limits`. Создаём лимиты с currency аккаунта. Но мульти-валютность вне скоупа — просто сохраняем для будущего.

---

## Файлы для создания/изменения (сводка)

### Новые файлы (создать):
| Сервис | Файл | Назначение |
|--------|-------|-----------|
| user-service | `db/changelog/changes/v1.4.0-create-account-limits-table.sql` | Миграция |
| user-service | `account/entity/AccountLimits.java` | Entity |
| user-service | `account/repo/AccountLimitsRepository.java` | Repository |
| user-service | `account/dto/request/AccountLimitsUpdateRequest.java` | DTO |
| user-service | `account/dto/response/AccountLimitsResponse.java` | DTO |
| transaction-service | `config/RedisConfig.java` | Redis конфиг |
| transaction-service | `transaction/service/DailyLimitTracker.java` | Redis daily counter |
| transaction-service | `transaction/client/dto/AccountLimitsResponse.java` | Feign DTO |
| transaction-service | `transaction/exception/LimitExceededException.java` | Exception |
| transaction-service | `transaction/exception/DailyLimitExceededException.java` | Exception |
| integration-tests | `dto/AccountLimitsDto.java` | Test DTO |
| integration-tests | `scenario/UserLimitsIT.java` | E2E тесты |

### Существующие файлы (изменить):
| Сервис | Файл | Что менять |
|--------|-------|-----------|
| user-service | `db/changelog/db.changelog-master.yaml` | + include v1.4.0 |
| user-service | `account/service/AccountService.java` | + getLimits(), updateLimits(), createDefaultLimits(), inject repo |
| user-service | `account/controller/AccountController.java` | + GET/PUT limits endpoints |
| transaction-service | `pom.xml` | + spring-boot-starter-data-redis |
| transaction-service | `application.yaml` | + spring.data.redis config |
| transaction-service | `client/AccountClient.java` | + getLimits() method |
| transaction-service | `client/dto/AccountClientFallback.java` | + getLimits() fallback |
| transaction-service | `service/TransactionServiceImpl.java` | + checkLimits(), modify transfer() & withdraw() |
| transaction-service | `controller/TransactionControllerAdvice.java` | + exception handlers |
| docker-compose.yml | root | + REDIS_HOST/PORT for transaction-service |
| integration-tests | `client/BaseClient.java` | + put() method |
| integration-tests | `client/AccountClient.java` | + getLimits(), updateLimits() |
