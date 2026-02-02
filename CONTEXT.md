# JBank API - Project Context

## 📋 Project Overview

**JBank API** - это монолитное REST API приложение для банковской системы, разработанное на Spring Boot 4.0.1 с использованием Java 21.

**Основные функции:**
- Управление пользователями и их профилями
- Управление банковскими счетами
- Выполнение финансовых транзакций (переводы, пополнения, снятия)
- История транзакций с фильтрацией и пагинацией

---

## 🛠 Technology Stack

### Core
- **Java:** 21
- **Spring Boot:** 4.0.1
- **Maven:** Build tool

### Frameworks & Libraries
- **Spring Data JPA:** Data access layer
- **Spring Web MVC:** REST API
- **Hibernate:** ORM with PostgreSQL dialect
- **Liquibase:** Database migration management
- **Lombok:** Boilerplate code reduction
- **SpringDoc OpenAPI:** API documentation (Swagger UI)
- **Jakarta Validation:** Bean validation

### Database
- **PostgreSQL:** 16-alpine
- **Connection:** `localhost:5433/jbank_db`

### Infrastructure (docker-compose.yml)
- **PostgreSQL 16:** Primary database (`localhost:5433`)
- **Redis 7:** Velocity checks for fraud detection (`localhost:6379`)
- **MongoDB 7:** Fraud check audit history (`localhost:27017/jbank_fraud`)
- **Spring DevTools:** Development hot-reload

---

## 🏗 Project Architecture

Проект следует **многослойной архитектуре** с разделением по доменам (Domain-Driven Design):

```
src/main/java/kg/ademity/jbank_api/
│
├── JbankApiApplication.java          # Main entry point
│
├── common/                            # Shared components
│   ├── config/
│   │   └── ResilienceConfig.java      # Resilience4j retry configuration
│   └── dto/response/
│       └── ErrorResponse.java         # Unified error response
│
├── user/                              # User Domain
│   ├── entity/
│   │   ├── User.java                  # User entity (authentication)
│   │   └── UserProfile.java           # User profile (business data)
│   ├── repo/
│   │   ├── UserRepository.java
│   │   └── UserProfileRepository.java
│   ├── service/
│   │   ├── UserService.java
│   │   └── UserProfileService.java
│   ├── controller/
│   │   ├── UserController.java
│   │   └── UserControllerAdvice.java  # Exception handling
│   ├── mapper/
│   │   ├── UserMapper.java            # Entity -> DTO mapping
│   │   └── UserProfileMapper.java
│   └── dto/
│       ├── request/
│       │   ├── CreateUserRequest.java
│       │   └── UpdateUserProfileRequest.java
│       └── response/
│           ├── UserResponse.java
│           └── UserProfileResponse.java
│
├── account/                           # Account Domain
│   ├── entity/
│   │   ├── Account.java               # Bank account with business logic
│   │   └── AccountType.java           # CHECKING, SAVINGS, CREDIT
│   ├── repo/
│   │   └── AccountRepository.java
│   ├── service/
│   │   └── AccountService.java
│   ├── controller/
│   │   ├── AccountController.java
│   │   └── AccountControllerAdvice.java
│   ├── mapper/
│   │   └── AccountMapper.java
│   ├── exception/
│   │   └── AccountNotFoundException.java
│   └── dto/
│       ├── request/
│       │   ├── AccountCreateRequest.java
│       │   ├── AccountDepositRequest.java
│       │   └── AccountWithdrawRequest.java
│       └── response/
│           └── AccountResponse.java
│
├── transaction/                       # Transaction Domain
│   ├── entity/
│   │   ├── Transaction.java           # Financial transaction
│   │   ├── TransactionType.java       # TRANSFER, DEPOSIT, WITHDRAWAL
│   │   └── TransactionStatus.java     # PENDING, COMPLETED, FAILED
│   ├── repo/
│   │   └── TransactionRepository.java
│   ├── service/
│   │   ├── TransactionService.java
│   │   ├── TransactionServiceImpl.java
│   │   ├── BatchTransactionService.java      # Batch operations interface
│   │   └── BatchTransactionServiceImpl.java  # Parallel batch transfers
│   ├── controller/
│   │   ├── TransactionController.java
│   │   ├── BatchTransactionController.java   # Batch endpoints
│   │   └── TransactionControllerAdvice.java
│   ├── mapper/
│   │   └── TransactionMapper.java
│   ├── annotation/                    # AOP annotations
│   │   ├── ExecutionTime.java         # Method timing annotation
│   │   └── ExecutionTimeAspect.java   # Timing aspect implementation
│   ├── exception/
│   │   ├── InsufficientFundsException.java
│   │   ├── SameAccountTransferException.java
│   │   └── TransactionNotFoundException.java
│   └── dto/
│       ├── request/
│       │   ├── TransferRequest.java
│       │   ├── BatchTransferRequest.java     # Batch transfer request
│       │   ├── TransactionDepositRequest.java
│       │   ├── TransactionWithdrawRequest.java
│       │   └── TransactionFilterRequest.java
│       └── response/
│           ├── TransactionResponse.java
│           ├── BatchTransferResponse.java           # Simple batch response
│           ├── DetailedBatchTransferResponse.java   # Detailed batch response
│           └── FailedTransfer.java                  # Failed transfer details
│
└── fraud/                             # Fraud Detection Domain
    ├── config/
    │   ├── FraudProperties.java       # Configuration from application.yaml
    │   └── RedisConfig.java           # Redis template configuration
    ├── model/
    │   ├── RiskLevel.java             # CRITICAL, HIGH, MEDIUM, LOW, NONE
    │   ├── FraudDecision.java         # APPROVED, MANUAL_REVIEW, BLOCKED
    │   ├── FraudRuleType.java         # Types of fraud rules with scores (8 rules)
    │   ├── RuleResult.java            # Single rule evaluation result
    │   └── FraudCheckResult.java      # Aggregated check result
    ├── rule/
    │   ├── FraudRule.java             # Rule interface
    │   ├── CriticalAmountRule.java    # Rule 1: amount >= 50,000 (10 pts)
    │   ├── NightTransactionRule.java  # Rule 2: time 02:00-05:00 (3 pts)
    │   ├── ExtremeVelocityRule.java   # Rule 3: >= 11 tx/hour (10 pts)
    │   ├── HighVelocityRule.java      # Rule 4: 6-10 tx/hour (3 pts)
    │   ├── RoundAmountRule.java       # Rule 5: divisible by 1000 (3 pts)
    │   ├── NewRecipientRule.java      # Rule 6: first transfer (1 pt)
    │   ├── LargeAmountRule.java       # Rule 7: 10,000-50,000 (1 pt)
    │   └── UnusualAmountRule.java     # Rule 8: > 3x average (1 pt)
    ├── document/
    │   └── FraudCheckDocument.java    # MongoDB document for audit
    ├── repository/
    │   └── FraudCheckRepository.java  # MongoDB repository
    ├── service/
    │   ├── FraudDetectionService.java # Main fraud detection logic
    │   ├── FraudAdminService.java     # Admin review and statistics
    │   └── VelocityService.java       # Redis-based velocity tracking
    ├── controller/
    │   └── FraudAdminController.java  # Admin API endpoints
    ├── exception/
    │   └── TransactionBlockedException.java
    └── dto/
        ├── FraudErrorResponse.java    # API error response for blocked tx
        ├── ReviewRequest.java         # Admin review request
        ├── FraudCheckResponse.java    # Fraud check details response
        └── FraudStatisticsResponse.java # Statistics response
```

---

## 🗄 Database Schema

### Migration Strategy
- **Tool:** Liquibase
- **Master Changelog:** `db/changelog/db.changelog-master.yaml`
- **Versioning:** Sequential versioned migrations (v1.0.0 - v1.5.0)

### Tables

#### 1. `users` (v1.0.0)
```sql
CREATE TABLE users (
    id         UUID PRIMARY KEY,
    username   VARCHAR(255) NOT NULL,
    password   VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP
);
```
**Назначение:** Хранение учетных данных пользователей (authentication)

#### 2. `user_profiles` (v1.1.0)
```sql
CREATE TABLE user_profiles (
    id            UUID PRIMARY KEY,
    user_id       UUID NOT NULL UNIQUE,
    first_name    VARCHAR(100),
    last_name     VARCHAR(100),
    email         VARCHAR(255) NOT NULL UNIQUE,
    phone         VARCHAR(20),
    date_of_birth DATE,
    created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP,
    CONSTRAINT fk_user_profiles_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE
);

-- Indexes
CREATE INDEX idx_user_profiles_user_id ON user_profiles(user_id);
CREATE INDEX idx_user_profiles_email ON user_profiles(email);
```
**Назначение:** Личные данные пользователей (business data)
**Связь:** OneToOne с `users` (cascade delete)

#### 3. `accounts` (v1.2.0)
```sql
CREATE TABLE accounts (
    id             UUID PRIMARY KEY,
    user_id        UUID NOT NULL,
    account_number VARCHAR(20) NOT NULL UNIQUE,
    account_type   VARCHAR(20) NOT NULL,
    balance        DECIMAL(19, 2) NOT NULL DEFAULT 0.00,
    currency       VARCHAR(3) NOT NULL DEFAULT 'USD',
    is_active      BOOLEAN NOT NULL DEFAULT true,
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP,
    CONSTRAINT fk_accounts_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE
);

-- Indexes
CREATE INDEX idx_accounts_user_id ON accounts(user_id);
CREATE INDEX idx_accounts_account_number ON accounts(account_number);
```
**Назначение:** Банковские счета пользователей
**Связь:** ManyToOne с `users` (cascade delete)

#### 4. `transactions` (v1.3.0)
```sql
CREATE TABLE transactions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    from_account_id UUID REFERENCES accounts(id),
    to_account_id   UUID REFERENCES accounts(id),
    amount          NUMERIC(19, 4) NOT NULL,
    type            VARCHAR(20) NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    description     TEXT,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at    TIMESTAMP,
    CONSTRAINT chk_accounts
        CHECK (from_account_id IS NOT NULL OR to_account_id IS NOT NULL)
);

-- Indexes
CREATE INDEX idx_transactions_from_account ON transactions(from_account_id);
CREATE INDEX idx_transactions_to_account ON transactions(to_account_id);
CREATE INDEX idx_transactions_created_at ON transactions(created_at DESC);
```
**Назначение:** История финансовых транзакций
**Связь:** ManyToOne с `accounts` (nullable для DEPOSIT/WITHDRAWAL)

#### 5. Sequences & Constraints (v1.5.0)
```sql
-- Sequence для генерации номеров счетов
CREATE SEQUENCE account_number_seq START WITH 1 INCREMENT BY 1;

-- Constraint: валидация полей транзакции по типу
ALTER TABLE transactions ADD CONSTRAINT chk_transaction_accounts_by_type CHECK (
    (type = 'TRANSFER' AND from_account_id IS NOT NULL AND to_account_id IS NOT NULL)
    OR (type = 'DEPOSIT' AND from_account_id IS NULL AND to_account_id IS NOT NULL)
    OR (type = 'WITHDRAWAL' AND from_account_id IS NOT NULL AND to_account_id IS NULL)
);
```
**Назначение:**
- `account_number_seq`: Генерация уникальных номеров счетов формата `YYYYMMDD000001`
- `chk_transaction_accounts_by_type`: Гарантирует корректность from/to account по типу операции

### MongoDB Collection: `fraud_checks`

```javascript
{
  _id: ObjectId,
  transactionId: UUID,
  fromAccountId: UUID,
  toAccountId: UUID,
  amount: Decimal128,
  triggeredRules: [
    { ruleType: "NIGHT_TRANSACTION", riskLevel: "MEDIUM", score: 3, description: "..." }
  ],
  totalScore: 6,
  decision: "MANUAL_REVIEW",
  checkedAt: ISODate,
  manualReview: {           // null if not yet reviewed
    reviewedBy: "admin",
    reviewedAt: ISODate,
    finalDecision: "APPROVED",
    comment: "Called customer, confirmed"
  }
}
```
**Назначение:** Audit trail всех fraud проверок для анализа и статистики

### Redis Keys

```
fraud:velocity:{accountId}  ->  integer (transaction count)
TTL: 60 minutes (auto-expiry for sliding window)
```
**Назначение:** Velocity tracking для обнаружения card testing атак

---

## 🎯 Domain Models

### User Domain

#### User Entity
**Назначение:** Аутентификация и авторизация
```java
@Entity
@Table(name = "users")
public class User {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String username;  // Unique, NOT NULL
    private String password;  // TODO: BCrypt hashing

    @OneToOne(mappedBy = "user", cascade = ALL, orphanRemoval = true)
    private UserProfile profile;

    @OneToMany(mappedBy = "user", cascade = ALL, orphanRemoval = true)
    private List<Account> accounts = new ArrayList<>();

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
```

**Важные методы:**
- `setProfile()`: Bidirectional sync helper
- `addAccount()`, `removeAccount()`: Bidirectional sync helpers

#### UserProfile Entity
**Назначение:** Бизнес-данные пользователя
```java
@Entity
@Table(name = "user_profiles")
public class UserProfile {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = LAZY)
    @JoinColumn(name = "user_id", unique = true, nullable = false)
    private User user;

    private String firstName;
    private String lastName;
    private String email;      // NOT NULL, UNIQUE
    private String phone;
    private LocalDate dateOfBirth;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
```

**Архитектурное решение:**
UserProfile НЕ создается автоматически при создании User. Создание происходит при первом PUT запросе к `/api/users/{userId}/profile`.

**Причина:** Email обязателен в БД, но не требуется при регистрации User.

### Account Domain

#### Account Entity
**Назначение:** Банковский счет с бизнес-логикой
```java
@Entity
@Table(name = "accounts")
public class Account {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    private String accountNumber;      // Unique, auto-generated

    @Enumerated(EnumType.STRING)
    private AccountType accountType;   // CHECKING, SAVINGS, CREDIT

    private BigDecimal balance = BigDecimal.ZERO;
    private String currency = "USD";
    private Boolean isActive = true;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Business methods
    public void debit(BigDecimal amount) {
        if (amount.compareTo(ZERO) <= 0)
            throw new IllegalArgumentException("Amount must be positive");
        if (balance.compareTo(amount) < 0)
            throw new IllegalStateException("Insufficient funds");
        balance = balance.subtract(amount);
    }

    public void credit(BigDecimal amount) {
        if (amount.compareTo(ZERO) <= 0)
            throw new IllegalArgumentException("Amount must be positive");
        balance = balance.add(amount);
    }
}
```

**Ключевые особенности:**
- **BigDecimal** для точности финансовых операций
- **Бизнес-логика в Entity** (Domain-Driven Design)
- **Account Number** генерируется автоматически через DB sequence (формат: `YYYYMMDD000001`)

### Transaction Domain

#### Transaction Entity
**Назначение:** Запись финансовой транзакции
```java
@Entity
@Table(name = "transactions")
@Getter @Setter @Builder
public class Transaction {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = LAZY)
    @JoinColumn(name = "from_account_id")
    private Account fromAccount;  // Nullable для DEPOSIT

    @ManyToOne(fetch = LAZY)
    @JoinColumn(name = "to_account_id")
    private Account toAccount;    // Nullable для WITHDRAWAL

    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    private TransactionType type;      // TRANSFER, DEPOSIT, WITHDRAWAL

    @Enumerated(EnumType.STRING)
    private TransactionStatus status;  // PENDING, COMPLETED, FAILED

    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
}
```

**Архитектурное решение:**
Используется `@Getter @Setter` вместо `@Data` для избежания LazyInitializationException при вызове equals/hashCode на lazy-loaded полях.

---

## 🔌 API Endpoints

### User Endpoints (`/api/users`)

| Method | Endpoint | Description | Response |
|--------|----------|-------------|----------|
| GET | `/{userId}` | Get user by ID | 200: UserResponse<br>404: Not Found |
| POST | `/` | Create user | 201: UserResponse<br>400: Username exists |
| DELETE | `/{userId}` | Delete user | 204: No Content |
| GET | `/{userId}/profile` | Get user profile | 200: UserProfileResponse<br>404: Not Found |
| PUT | `/{userId}/profile` | Update/create profile | 200: UserProfileResponse<br>400: Email exists |

### Account Endpoints (`/api/accounts`)

| Method | Endpoint | Description | Response |
|--------|----------|-------------|----------|
| GET | `/user/{userId}` | Get all user accounts | 200: List\<AccountResponse\> |
| GET | `/{accountId}` | Get account by ID | 200: AccountResponse<br>404: Not Found |
| POST | `/user/{userId}` | Create account | 201: AccountResponse<br>404: User not found |
| POST | `/{accountId}/deposit` | Deposit money | 200: AccountResponse |
| POST | `/{accountId}/withdraw` | Withdraw money | 200: AccountResponse<br>400: Insufficient funds |
| DELETE | `/{accountId}` | Delete account | 204: No Content<br>400: Balance not zero |

### Transaction Endpoints (`/api/transactions`)

| Method | Endpoint | Description | Response |
|--------|----------|-------------|----------|
| POST | `/transfer` | Transfer between accounts | 201: TransactionResponse<br>400: Same account/Insufficient funds |
| POST | `/deposit` | Deposit to account | 201: TransactionResponse |
| POST | `/withdraw` | Withdraw from account | 201: TransactionResponse<br>400: Insufficient funds |
| GET | `/{id}` | Get transaction by ID | 200: TransactionResponse<br>404: Not Found |
| GET | `/account/{accountId}` | Get account history (paginated) | 200: Page\<TransactionResponse\> |
| GET | `/filter` | Get transactions with filters | 200: Page\<TransactionResponse\> |

**Filter Parameters:**
- `accountId`: Filter by account
- `type`: TRANSFER, DEPOSIT, WITHDRAWAL
- `status`: PENDING, COMPLETED, FAILED
- `dateFrom`, `dateTo`: Date range
- `page`, `size`: Pagination (default: 0, 20)

### Batch Transaction Endpoints (`/api/transactions/batch`)

| Method | Endpoint | Description | Response |
|--------|----------|-------------|----------|
| POST | `/transfer-virtual` | Parallel batch transfers (Virtual Threads) | 200: DetailedBatchTransferResponse |

**Request Body (BatchTransferRequest):**
```json
{
  "transfers": [
    {
      "fromAccountId": "uuid",
      "toAccountId": "uuid",
      "amount": 1000.00,
      "description": "Payment"
    }
  ]
}
```

**Response (DetailedBatchTransferResponse):**
- `totalAttempted`: Total number of transfers
- `successfulCount`: Number of successful transfers
- `failedCount`: Number of failed transfers
- `successful`: List of TransactionResponse
- `failed`: List of FailedTransfer (with errorMessage, errorType)

### Fraud Admin Endpoints (`/api/admin/fraud`)

| Method | Endpoint | Description | Response |
|--------|----------|-------------|----------|
| GET | `/pending` | Get transactions pending manual review (paginated) | 200: Page\<FraudCheckResponse\> |
| GET | `/{id}` | Get fraud check by MongoDB ID | 200: FraudCheckResponse<br>400: Not Found |
| GET | `/transaction/{transactionId}` | Get fraud check by transaction UUID | 200: FraudCheckResponse<br>400: Not Found |
| POST | `/{id}/review` | Approve or reject transaction | 200: FraudCheckResponse<br>400: Invalid state |
| GET | `/statistics` | Get statistics for a period | 200: FraudStatisticsResponse |
| GET | `/statistics/last-month` | Get statistics for last 30 days | 200: FraudStatisticsResponse |

**Review Request (POST /{id}/review):**
```json
{
  "decision": "APPROVED",  // or "BLOCKED"
  "comment": "Called customer, confirmed legitimate transfer"
}
```
Header: `X-Admin-Username: admin_name`

**Statistics Response:**
```json
{
  "periodStart": "2026-01-01T00:00:00",
  "periodEnd": "2026-01-22T00:00:00",
  "totalChecked": 10000,
  "autoApproved": 9500,
  "autoBlocked": 200,
  "manualReview": 300,
  "manualApproved": 250,
  "manualRejected": 40,
  "pendingReview": 10,
  "ruleTriggeredCounts": {
    "CRITICAL_AMOUNT": 50,
    "NIGHT_TRANSACTION": 500,
    "ROUND_AMOUNT": 300,
    ...
  }
}
```

---

## 🎨 Architectural Patterns & Best Practices

### 1. DTO Pattern (Request/Response Separation)

**Именование:**
- Request: `CreateUserRequest`, `UpdateUserProfileRequest`
- Response: `UserResponse`, `AccountResponse`

**Технология:**
- Java Records для immutability
- Jakarta Validation для валидации
- Swagger @Schema для документации

**Пример:**
```java
@Schema(description = "Request to create a new user")
public record CreateUserRequest(
    @Schema(description = "Username", example = "john_doe", required = true)
    @NotBlank(message = "Username is required")
    @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
    String username,

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 100, message = "Password must be at least 8 characters")
    String password
) {}
```

### 2. Mapper Pattern

**Стратегия:** @Component mappers (user, account, transaction domains)

**Пример:**
```java
@Component
public class UserMapper {
    public UserResponse from(User user) {
        return new UserResponse(
            user.getId(),
            user.getUsername(),
            user.getCreatedAt(),
            user.getUpdatedAt()
        );
    }
}
```

**Исключение:** UserProfileResponse имеет static `from()` метод (legacy)

### 3. Exception Handling

**Стратегия:** @RestControllerAdvice per domain

**Unified ErrorResponse:**
```java
public record ErrorResponse(
    int status,
    String message,
    LocalDateTime timestamp
) {
    public static ErrorResponse of(int status, String message) {
        return new ErrorResponse(status, message, LocalDateTime.now());
    }
}
```

**Domain-specific Handlers:**
- `UserControllerAdvice`: EntityNotFoundException, IllegalArgumentException
- `AccountControllerAdvice`: EntityNotFoundException, IllegalArgumentException, IllegalStateException
- `TransactionControllerAdvice`: AccountNotFoundException, InsufficientFundsException, TransactionBlockedException (403 Forbidden)

**Пример:**
```java
@RestControllerAdvice
public class TransactionControllerAdvice {
    @ExceptionHandler(AccountNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleAccountNotFound(AccountNotFoundException e) {
        return new ErrorResponse(404, e.getMessage(), LocalDateTime.now());
    }

    @ExceptionHandler(InsufficientFundsException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleInsufficientFunds(InsufficientFundsException e) {
        return new ErrorResponse(400, e.getMessage(), LocalDateTime.now());
    }
}
```

### 4. Repository Pattern

**Технология:** Spring Data JPA с custom queries

**Примеры:**
```java
public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByUsername(String username);
    boolean existsByUsername(String username);

    @Modifying
    @Transactional
    void deleteByUsername(String username);

    @Modifying
    @Transactional
    @Query("UPDATE User u SET u.username = :username, u.updatedAt = :now WHERE u.id = :id")
    int updateUsernameById(@Param("username") String username,
                           @Param("now") LocalDateTime now,
                           @Param("id") UUID uuid);
}
```

**Важно:** Все `@Modifying` queries требуют `@Transactional` (Spring, не JTA!)

### 5. Service Layer Pattern

**Стратегия:**
- `@Transactional(readOnly = true)` на уровне класса
- `@Transactional` на методах записи
- Валидация бизнес-правил в Service layer

**Пример:**
```java
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccountService {
    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    private final AccountMapper accountMapper;

    @Transactional
    public AccountResponse withdraw(UUID accountId, AccountWithdrawRequest request) {
        Account account = accountRepository.findById(accountId)
            .orElseThrow(() -> new EntityNotFoundException("Account not found: " + accountId));

        // Business logic in Entity
        account.debit(request.amount());

        Account saved = accountRepository.save(account);
        return accountMapper.from(saved);
    }
}
```

### 6. Entity Design

**JPA Lifecycle Callbacks:**
```java
@PrePersist
protected void onCreate() {
    createdAt = LocalDateTime.now();
}

@PreUpdate
protected void onUpdate() {
    updatedAt = LocalDateTime.now();
}
```

**Bidirectional Relationships:**
```java
public void addAccount(Account account) {
    accounts.add(account);
    account.setUser(this);  // Sync bidirectional relationship
}
```

**Lombok Annotations:**
- Entities: `@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor`
- **НЕ** используем `@Data` (проблемы с lazy loading)

### 7. Validation Strategy

**Layers:**
1. **DTO Layer:** Jakarta Validation (@NotNull, @NotBlank, @Email, etc.)
2. **Service Layer:** Business rules validation
3. **Entity Layer:** Business invariants (debit/credit methods)

**Validation Messages:**
```java
@NotNull(message = "Source account ID is required")
@DecimalMin(value = "0.01", message = "Amount must be greater than 0")
BigDecimal amount
```

### 8. Virtual Threads (Java 21)

**Использование:** Batch операции с параллельной обработкой

```java
try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
    List<CompletableFuture<TransactionResponse>> futures = requests.stream()
        .map(req -> CompletableFuture.supplyAsync(
            () -> transactionService.transfer(req), executor))
        .toList();
    // Process results...
}
```

**Преимущества:**
- Легковесные потоки (миллионы одновременно)
- Автоматическое управление ресурсами (try-with-resources)
- Идеально для I/O-bound операций (DB calls)

### 9. AOP - Execution Time Logging

**Аннотация:** `@ExecutionTime`
```java
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ExecutionTime {
    String value() default "";
}
```

**Aspect:**
```java
@Around("@annotation(ExecutionTime)")
public Object executionTime(ProceedingJoinPoint joinPoint) throws Throwable {
    long start = System.currentTimeMillis();
    try {
        return joinPoint.proceed();
    } finally {
        log.info("[{}] executed in {} ms", description, System.currentTimeMillis() - start);
    }
}
```

**Использование:**
```java
@ExecutionTime("Batch Transfer - Virtual Threads")
public DetailedBatchTransferResponse detailedBatchTransfer(BatchTransferRequest request) { ... }
```

### 10. Resilience4j Retry

**Конфигурация:** `ResilienceConfig.java`
```java
@Bean
public RetryRegistry retryRegistry() {
    RetryConfig config = RetryConfig.custom()
        .maxAttempts(3)
        .waitDuration(Duration.ofMillis(100))
        .retryExceptions(DataAccessException.class)
        .ignoreExceptions(InsufficientFundsException.class, IllegalArgumentException.class)
        .build();
    return RetryRegistry.of(config);
}
```

**Назначение:** Повторные попытки при временных ошибках БД
**Статус:** Сконфигурирован в application.yaml (готов к использованию)

### 11. Atomic Database Operations

**AccountRepository** содержит атомарные операции для concurrency-safe переводов:

```java
// Атомарное списание с проверкой баланса
@Modifying
@Query(value = """
    UPDATE accounts SET balance = balance - :amount
    WHERE id = :accountId AND balance >= :amount
    """, nativeQuery = true)
int debitAtomic(UUID accountId, BigDecimal amount);

// Атомарное пополнение
@Modifying
@Query(value = """
    UPDATE accounts SET balance = balance + :amount
    WHERE id = :accountId
    """, nativeQuery = true)
int creditAtomic(UUID accountId, BigDecimal amount);
```

**Преимущества:**
- Race condition prevention
- Одна атомарная операция вместо SELECT + UPDATE
- Возвращает количество затронутых строк для проверки успеха

### 12. API Documentation (Swagger/OpenAPI)

**Конфигурация:** SpringDoc OpenAPI 3.0.1

**Annotations:**
- `@Tag`: Controller-level description
- `@Operation`: Endpoint description
- `@ApiResponse/@ApiResponses`: Response documentation
- `@Parameter`: Path variable/request param description
- `@Schema`: DTO field documentation

**Пример:**
```java
@RestController
@RequestMapping("/api/users")
@Tag(name = "Users", description = "User management APIs")
public class UserController {

    @PostMapping
    @Operation(summary = "Create user", description = "Creates a new user with empty profile")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "201", description = "User created"),
        @ApiResponse(responseCode = "400", description = "Invalid input or username already exists")
    })
    public ResponseEntity<UserResponse> createUser(@Valid @RequestBody CreateUserRequest request) {
        // ...
    }
}
```

**Swagger UI:** http://localhost:8080/swagger-ui.html

### 13. Fraud Detection System

**Архитектура:** Strategy Pattern для правил + scoring model

**8 правил с централизованными score в FraudRuleType:**

| Правило | Условие | Баллы | Уровень |
|---------|---------|-------|---------|
| CRITICAL_AMOUNT | amount >= 50,000 | 10 | CRITICAL |
| EXTREME_VELOCITY | >= 11 tx/час | 10 | CRITICAL |
| NIGHT_TRANSACTION | 02:00-05:00 | 3 | MEDIUM |
| HIGH_VELOCITY | 6-10 tx/час | 3 | MEDIUM |
| ROUND_AMOUNT | кратно 1000 | 3 | MEDIUM |
| NEW_RECIPIENT | первый перевод | 1 | LOW |
| LARGE_AMOUNT | 10,000-50,000 | 1 | LOW |
| UNUSUAL_AMOUNT | > 3x среднего | 1 | LOW |

**Решения по сумме баллов:**
- 0-4 баллов → APPROVED (автоматически разрешено)
- 5-9 баллов → MANUAL_REVIEW (требует ручной проверки админом)
- >= 10 баллов → BLOCKED (автоматически заблокировано)

**Технический стек:**
- **Redis:** velocity tracking (TTL 60 минут для автоматического сброса счётчика)
- **MongoDB:** audit trail (история всех проверок с деталями правил)

**Интеграция с TransactionServiceImpl:**
```java
FraudCheckResult fraudResult = fraudDetectionService.checkTransaction(
    transactionId, fromAccountId, toAccountId, amount);
if (fraudResult.decision() == FraudDecision.BLOCKED) {
    throw new TransactionBlockedException(fraudResult);
}
```

---

## 🔐 Security Considerations

### Current State (MVP)
- ❌ **NO AUTHENTICATION/AUTHORIZATION** (MVP version)
- ❌ Passwords stored in **plain text** (marked with TODO)
- ❌ No role-based access control

### TODO for Production
1. Implement Spring Security
2. Add BCryptPasswordEncoder for password hashing
3. Implement JWT-based authentication
4. Add role-based authorization (USER, ADMIN)
5. Add audit logging for financial operations
6. Implement transaction idempotency
7. Add rate limiting for sensitive operations

---

## 🧪 Testing Strategy

### Current State
- Basic Spring Boot Test infrastructure in place
- Test dependencies configured (spring-boot-starter-*-test)

### TODO
- Unit tests for Services (business logic)
- Integration tests for Repositories
- Controller tests with MockMvc
- Transaction consistency tests
- Liquibase rollback tests

---

## 🚀 Running the Application

### Prerequisites
- Docker & Docker Compose
- Java 21
- Maven

### Steps

1. **Start PostgreSQL:**
```bash
docker-compose up -d
```

2. **Run Application:**
```bash
mvn spring-boot:run
```

3. **Access:**
- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html
- Database: localhost:5433 (admin/admin)

### Database Connection
```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5433/jbank_db
    username: admin
    password: admin
```

---

## 📊 Key Metrics

### Entities
- 4 main entities (User, UserProfile, Account, Transaction)
- 1 MongoDB document (FraudCheckDocument)
- 6 enums (AccountType, TransactionType, TransactionStatus, RiskLevel, FraudDecision, FraudRuleType)

### Endpoints
- 24 REST endpoints across 5 controllers
  - UserController: 5 endpoints
  - AccountController: 6 endpoints
  - TransactionController: 6 endpoints
  - BatchTransactionController: 1 endpoint
  - FraudAdminController: 6 endpoints (admin review & statistics)
- Swagger documentation for all endpoints

### Database
- **PostgreSQL:** 4 tables with proper indexes and foreign keys
- **MongoDB:** 1 collection (fraud_checks) for audit trail
- **Redis:** velocity tracking with TTL-based sliding window
- Cascade delete for data integrity
- 6 Liquibase migrations (v1.0.0 - v1.5.0)
- Atomic operations for concurrent access
- DB-level transaction type validation constraint

### Code Organization
- 82 Java files
- 5 domains: user, account, transaction, fraud, common
- Complete fraud detection system: 8 rules, admin API, statistics
- Clean domain separation
- Consistent naming conventions
- AOP for cross-cutting concerns

---

## 🎯 Architectural Decisions

### 1. User vs UserProfile Separation
**Решение:** Разделить на две сущности
**Причина:** Разделение concerns - User для auth, UserProfile для бизнес-данных
**Trade-off:** Дополнительная сложность, но лучшая масштабируемость

### 2. Lazy Profile Creation
**Решение:** UserProfile создается при первом PUT запросе
**Причина:** Email обязателен в профиле, но не требуется при регистрации
**Trade-off:** GET на несуществующий профиль возвращает 404 (acceptable)

### 3. Business Logic in Entities
**Решение:** debit()/credit() методы в Account entity
**Причина:** Domain-Driven Design - rich domain model
**Trade-off:** Entity не должны быть anemic, но и не слишком толстыми

### 4. @Getter/@Setter vs @Data
**Решение:** Использовать @Getter/@Setter для JPA entities
**Причина:** @Data генерирует equals/hashCode, что вызывает LazyInitializationException
**Trade-off:** Больше annotations, но безопаснее с Hibernate

### 5. Spring @Transactional vs JTA
**Решение:** Использовать Spring's @Transactional
**Причина:** Более легковесный, лучше интегрируется с Spring ecosystem
**Trade-off:** Привязка к Spring (acceptable для монолита)

### 6. Custom Exceptions vs Generic
**Решение:** Создавать domain-specific exceptions
**Причина:** Лучшая семантика, проще обработка в @ExceptionHandler
**Trade-off:** Больше классов, но cleaner code

### 7. Pagination in Transactions
**Решение:** Spring Data Pageable с default размером 20
**Причина:** История транзакций может быть очень большой
**Trade-off:** Client должен обрабатывать pagination

### 8. Account Number Generation
**Решение:** Database sequence + date prefix (`YYYYMMDD` + 6-digit sequence)
**Причина:** Уникальность гарантируется БД, читаемый формат
**Реализация:** `AccountRepository.nextAccountNumber()` через native query

---

## 🐛 Known Issues & TODOs

### Security
- [ ] Implement password hashing (BCryptPasswordEncoder)
- [ ] Add Spring Security
- [ ] Implement JWT authentication
- [ ] Add role-based authorization

### Business Logic
- [x] Improve account number generation algorithm (DB sequence) ✅
- [ ] Add transaction rollback mechanism
- [ ] Implement transaction idempotency
- [x] Add concurrent transaction handling (atomic operations) ✅
- [x] Add inactive account validation ✅
- [ ] Actually use Resilience4j retry in batch operations

### Data Integrity
- [ ] Add soft delete for critical data
- [ ] Implement audit trail
- [ ] Add data encryption for sensitive fields

### Testing
- [ ] Add comprehensive unit tests
- [ ] Add integration tests
- [ ] Add E2E tests
- [ ] Add performance tests

### Observability
- [x] Add execution time logging (AOP) ✅
- [ ] Add structured logging
- [ ] Add metrics (Micrometer)
- [ ] Add distributed tracing
- [ ] Add health checks

### Code Cleanup
- [x] Remove dead code in BatchTransactionServiceImpl ✅
- [x] Remove unused ExecutorService in TransactionServiceImpl ✅
- [x] Fix application.yaml resilience4j configuration ✅

---

## 📝 Code Style & Conventions

### Naming Conventions
- **Entities:** Singular nouns (User, Account, Transaction)
- **Tables:** Plural nouns (users, accounts, transactions)
- **DTOs:** `{Entity}Response`, `{Action}{Entity}Request`
- **Services:** `{Entity}Service`
- **Repositories:** `{Entity}Repository`
- **Controllers:** `{Entity}Controller`
- **Exceptions:** `{Description}Exception`

### Package Structure
```
domain/
  ├── entity/
  ├── repo/
  ├── service/
  ├── controller/
  ├── mapper/
  ├── exception/
  └── dto/
      ├── request/
      └── response/
```

### Annotations Order
1. Class-level: @Entity, @Table, @Getter, @Setter, @Builder, etc.
2. Field-level: @Id, @GeneratedValue, @Column, @ManyToOne, etc.
3. Method-level: @Transactional, @Override, etc.

### Import Organization
- jakarta.* (JPA, Validation)
- kg.ademity.* (internal)
- lombok.*
- org.springframework.*
- java.* (util, time, math)

---

## 🔗 Relationships Overview

```
User (1) ─────── (1) UserProfile
  │
  │
  └─── (1..N) Account (N) ────── (M) Transaction
```

**User ↔ UserProfile:** OneToOne, cascade ALL, orphan removal
**User ↔ Account:** OneToMany, cascade ALL, orphan removal
**Account ↔ Transaction:** ManyToOne (from/to can be null)

---

## 📦 Dependencies Summary

### Production
- spring-boot-starter-data-jpa
- spring-boot-starter-webmvc
- spring-boot-starter-liquibase
- spring-boot-starter-data-redis - Velocity checks (fraud detection)
- spring-boot-starter-data-mongodb - Fraud check audit history
- springdoc-openapi-starter-webmvc-ui (3.0.1)
- resilience4j-retry (2.3.0) - Retry mechanism
- jackson-module-parameter-names - JSON parameter names
- postgresql (runtime)
- lombok (compile-time)

### Development
- spring-boot-devtools

### Testing
- spring-boot-starter-data-jpa-test
- spring-boot-starter-liquibase-test
- spring-boot-starter-webmvc-test

---

## 🎓 Learning Resources

Этот проект демонстрирует:
1. **Spring Boot 4.0** best practices
2. **JPA/Hibernate** relationship management
3. **Liquibase** migration patterns
4. **REST API** design principles
5. **Domain-Driven Design** basics
6. **Exception handling** strategies
7. **API documentation** with OpenAPI
8. **Financial domain** modeling
9. **Fraud Detection System** - Strategy pattern, scoring model, multi-database architecture
10. **Multi-database integration** - PostgreSQL + Redis + MongoDB

---

**Last Updated:** 2026-01-22
**Version:** 0.0.1-SNAPSHOT
**Author:** JBank Development Team
