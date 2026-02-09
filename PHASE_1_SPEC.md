# Phase 1: Бизнес-фичи — Техническое задание

**Проект**: JBank  
**Цель**: Довести бизнес-логику до "production-like" уровня  
**Скоуп**: 3 фичи (из 4 оригинальных, scheduled transfers отложен)

---

## 1. User Limits (Лимиты на транзакции)

### Что делаем
Ограничения на переводы/снятия: лимит на одну транзакцию и дневной лимит.

### Где трогаем
- **user-service**: хранение и управление лимитами
- **transaction-service**: проверка лимитов перед выполнением операции
- **Redis** (уже в инфре): трекинг дневных сумм

### Требования

**Модель лимитов** (user-service, новая таблица `account_limits`):
```
account_id (FK) | single_tx_limit | daily_limit | currency
```
- Дефолтные лимиты при создании аккаунта: single = 10,000 USD, daily = 50,000 USD
- CRUD эндпоинты для управления лимитами (будущий админ-функционал)
- Liquibase миграция v1.4.0

**Проверка лимитов** (transaction-service):
- Перед transfer и withdraw проверять:
  1. `amount <= single_tx_limit` — иначе `LimitExceededException`
  2. `dailySpent + amount <= daily_limit` — иначе `DailyLimitExceededException`
- Дневной счётчик в Redis:
  ```
  Key:   limits:daily:{accountId}:{YYYY-MM-DD}
  Value: суммарный amount за день
  TTL:   до конца текущего дня (вычислять оставшееся время)
  ```
- Инкремент счётчика ПОСЛЕ успешной транзакции (не до)

**Новые Feign-эндпоинты** (user-service → transaction-service):
```
GET /api/accounts/{id}/limits → AccountLimitsResponse
```

**API** (user-service):
```
GET    /api/accounts/{id}/limits        — получить лимиты
PUT    /api/accounts/{id}/limits        — обновить лимиты
```

### Acceptance Criteria
- [ ] Перевод на сумму > single_tx_limit → 400 с понятным сообщением
- [ ] Несколько переводов, суммарно > daily_limit → 400
- [ ] Дневной счётчик сбрасывается в полночь (TTL)
- [ ] Deposit НЕ проверяет лимиты (только transfer и withdraw)
- [ ] Дефолтные лимиты создаются автоматически с аккаунтом

---

## 2. Balance Audit Log (История изменений баланса)

### Что делаем
Append-only лог всех изменений баланса аккаунта. Каждый debit/credit записывается.

### Где трогаем
- **user-service**: новая таблица, запись при каждой операции с балансом

### Требования

**Модель** (новая таблица `balance_audit_log`):
```
id (UUID PK)
account_id (FK, indexed)
operation_type (DEBIT | CREDIT)
amount (BigDecimal)
balance_before (BigDecimal)
balance_after (BigDecimal)
source (TRANSFER | DEPOSIT | WITHDRAWAL | SYSTEM)
reference_id (UUID, nullable — ID транзакции из transaction-service)
description (String, nullable)
created_at (timestamp, indexed)
```
- Liquibase миграция v1.5.0
- Таблица APPEND-ONLY: нет UPDATE/DELETE операций в коде

**Запись в лог**:
- В `AccountServiceImpl` при каждом `debit()` и `credit()` — создавать запись
- Для атомарных операций (`debitAtomic`, `creditAtomic`): запись после успешного UPDATE
- `reference_id` передаётся из transaction-service через Feign (добавить параметр в debit/credit эндпоинты)

**API**:
```
GET /api/accounts/{id}/audit?page=0&size=20&sort=createdAt,desc
GET /api/accounts/{id}/audit/summary — итого за период (from/to query params)
```

**Summary response**:
```json
{
  "accountId": "...",
  "period": { "from": "...", "to": "..." },
  "totalCredits": 15000.00,
  "totalDebits": 8500.00,
  "netChange": 6500.00,
  "operationCount": 12
}
```

### Acceptance Criteria
- [ ] Каждый deposit создаёт запись в audit log с balance_before/after
- [ ] Каждый transfer создаёт 2 записи (debit у отправителя, credit у получателя)
- [ ] reference_id связывает audit записи с transaction ID
- [ ] Пагинированная история доступна через API
- [ ] Summary корректно считает итоги за период

---

## 3. MANUAL_REVIEW → PENDING Flow (Холд денег)

### Что делаем
Сейчас MANUAL_REVIEW транзакции просто проходят. Нужен реальный flow: деньги холдятся, ждут решения админа, после чего завершаются или откатываются.

### Где трогаем
- **transaction-service**: новый статус PENDING, изменение transfer flow
- **user-service**: поддержка hold/release на аккаунте
- **fraud-service**: review эндпоинт уже есть, нужно добавить callback

### Требования

**Новый статус транзакции**: `PENDING` (между MANUAL_REVIEW решением и финальным статусом)

**State machine транзакции**:
```
                    ┌─── APPROVED ──→ debit/credit ──→ COMPLETED
FRAUD CHECK ───→───┤
                    ├─── MANUAL_REVIEW ──→ PENDING (hold) ──→ APPROVED ──→ COMPLETED
                    │                                       └→ REJECTED ──→ FAILED (release hold)
                    └─── BLOCKED ──→ BLOCKED
```

**Hold механизм** (user-service):
- Новое поле в `accounts`: `held_amount (BigDecimal, default 0)`
- Доступный баланс = `balance - held_amount`
- Новые internal эндпоинты:
  ```
  POST /api/accounts/{id}/hold    — body: { amount, referenceId }
  POST /api/accounts/{id}/release — body: { amount, referenceId }
  ```
- `hold`: проверить что `balance - held_amount >= amount`, увеличить `held_amount`
- `release`: уменьшить `held_amount`
- Все существующие проверки баланса (`debit`, `withdraw`) должны учитывать `held_amount`
- Liquibase миграция v1.6.0

**Изменение transfer flow** (transaction-service):
```
1. Validate (как сейчас)
2. Check limits (новое, из фичи 1)
3. FRAUD CHECK
   - APPROVED → debit/credit → COMPLETED (как сейчас)
   - BLOCKED → save as BLOCKED (как сейчас)
   - MANUAL_REVIEW:
     a. AccountClient.hold(fromAccount, amount)
     b. Save transaction as PENDING
     c. Return response с status=PENDING
```

**Review callback** (fraud-service → transaction-service):
- Когда админ делает review (`POST /api/admin/fraud/{id}/review`):
  - fraud-service вызывает transaction-service через новый Feign client
  - Новый эндпоинт в transaction-service:
    ```
    POST /api/transactions/{id}/resolve — body: { decision: APPROVED|REJECTED }
    ```
  - APPROVED: release hold → debit → credit → COMPLETED
  - REJECTED: release hold → FAILED

**Feign client** (новый, fraud-service → transaction-service):
```java
@FeignClient(name = "transaction-service")
public interface TransactionClient {
    @PostMapping("/api/transactions/{id}/resolve")
    void resolveTransaction(@PathVariable UUID id, @RequestBody ResolveRequest request);
}
```

### Acceptance Criteria
- [ ] Перевод с fraud score 5-9 → статус PENDING, деньги на холде
- [ ] `balance - held_amount` корректно отражает доступный баланс
- [ ] Попытка перевода сверх доступного баланса (с учётом холда) → ошибка
- [ ] Admin approve → холд снимается, деньги переводятся, статус COMPLETED
- [ ] Admin reject → холд снимается, деньги возвращаются, статус FAILED
- [ ] GET /api/accounts/{id} возвращает и balance, и availableBalance

---

## Что НЕ входит в Phase 1

- ❌ Scheduled/recurring transfers — откладываем на потом (требует Quartz/Scheduler, не критично для "production smell")
- ❌ Комиссии за переводы
- ❌ Мульти-валютность
- ❌ Нотификации (Phase 2, Kafka)

---

## Порядок реализации

```
1. Balance Audit Log     — самое простое, не ломает существующее
2. User Limits           — зависит от Redis (уже есть), затрагивает transfer flow
3. MANUAL_REVIEW flow    — самое сложное, зависит от лимитов (проверка в transfer flow)
```

Каждую фичу заканчиваем интеграционным тестом в `integration-tests/`.

---

## Обновление CONTEXT файла

После завершения Phase 1 обновить `CONTEXT_*DATE*.md`:
- Добавить `held_amount` в описание Account entity
- Добавить `account_limits` и `balance_audit_log` таблицы
- Обновить transfer flow диаграмму
- Добавить новые эндпоинты
- Обновить phases.md — отметить Phase 1 как завершённую
