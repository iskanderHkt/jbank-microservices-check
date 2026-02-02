# Детальный план миграции JBank на микросервисы

## Содержание

1. [Обзор миграции](#обзор-миграции)
2. [Шаг 1: Создание структуры проекта](#шаг-1-создание-структуры-проекта)
3. [Шаг 2: User Service](#шаг-2-user-service)
4. [Шаг 3: Transaction Service](#шаг-3-transaction-service)
5. [Шаг 4: Feign Client интеграция](#шаг-4-feign-client-интеграция)
6. [Шаг 5: Docker инфраструктура](#шаг-5-docker-инфраструктура)
7. [Шаг 6: API Gateway (Traefik)](#шаг-6-api-gateway-traefik)
8. [Шаг 7: Тестирование](#шаг-7-тестирование)
9. [Чеклист готовности](#чеклист-готовности)

---

## Обзор миграции

### Что было (монолит)

```
jbank-api/
├── user/          # User + UserProfile
├── account/       # Account
├── transaction/   # Transaction
├── fraud/         # Fraud Detection (8 правил)
└── common/        # Shared components
```

**Одна БД:** PostgreSQL (jbank_db) + MongoDB (fraud) + Redis (velocity)

### Что будет (микросервисы)

```
jbank-microservices/
├── user-service/           # User + UserProfile + Account
│   └── PostgreSQL: user_db
├── transaction-service/    # Transaction + Fraud (все 8 правил)
│   ├── PostgreSQL: transaction_db
│   ├── MongoDB: fraud_db
│   └── Redis
├── docker-compose.yml
├── traefik/
└── README.md
```

### Ключевые изменения

| Аспект | Монолит | Микросервисы |
|--------|---------|--------------|
| Базовый пакет | `kg.ademity.jbank_api` | `kg.ademity.user` / `kg.ademity.transaction` |
| БД | 1 PostgreSQL | 2 PostgreSQL (user_db, transaction_db) |
| FK между доменами | Есть | Нет (только UUID ссылки) |
| Вызовы между доменами | Прямые | Через Feign Client |
| Service Discovery | Нет | Consul |
| API Gateway | Нет | Traefik |

---

## Шаг 1: Создание структуры проекта

### 1.1 Создать директории

```bash
mkdir -p jbank-microservices/{user-service,transaction-service,traefik}
cd jbank-microservices
```

### 1.2 Структура user-service

```
user-service/
├── src/
│   └── main/
│       ├── java/kg/ademity/user/
│       │   ├── UserServiceApplication.java
│       │   ├── user/
│       │   │   ├── entity/
│       │   │   ├── repo/
│       │   │   ├── service/
│       │   │   ├── controller/
│       │   │   ├── mapper/
│       │   │   ├── dto/
│       │   │   └── exception/
│       │   ├── account/
│       │   │   ├── entity/
│       │   │   ├── repo/
│       │   │   ├── service/
│       │   │   ├── controller/
│       │   │   ├── mapper/
│       │   │   ├── dto/
│       │   │   └── exception/
│       │   └── common/
│       │       └── dto/
│       └── resources/
│           ├── application.yml
│           └── db/changelog/
├── Dockerfile
└── pom.xml
```

### 1.3 Структура transaction-service

```
transaction-service/
├── src/
│   └── main/
│       ├── java/kg/ademity/transaction/
│       │   ├── TransactionServiceApplication.java
│       │   ├── transaction/
│       │   │   ├── entity/
│       │   │   ├── repo/
│       │   │   ├── service/
│       │   │   ├── controller/
│       │   │   ├── mapper/
│       │   │   ├── dto/
│       │   │   ├── annotation/
│       │   │   └── exception/
│       │   ├── fraud/
│       │   │   ├── config/
│       │   │   ├── model/
│       │   │   ├── rule/
│       │   │   ├── document/
│       │   │   ├── repository/
│       │   │   ├── service/
│       │   │   ├── controller/
│       │   │   ├── dto/
│       │   │   └── exception/
│       │   ├── client/
│       │   │   └── AccountClient.java  # Feign Client
│       │   └── common/
│       │       └── dto/
│       └── resources/
│           ├── application.yml
│           └── db/changelog/
├── Dockerfile
└── pom.xml
```

---

## Шаг 2: User Service

### 2.1 pom.xml

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0
         https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>4.0.1</version>
        <relativePath/>
    </parent>

    <groupId>kg.ademity</groupId>
    <artifactId>user-service</artifactId>
    <version>1.0.0</version>
    <name>user-service</name>
    <description>User and Account microservice</description>

    <properties>
        <java.version>21</java.version>
        <spring-cloud.version>2024.0.0</spring-cloud.version>
    </properties>

    <dependencies>
        <!-- Spring Web -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-webmvc</artifactId>
        </dependency>

        <!-- Spring Data JPA -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-data-jpa</artifactId>
        </dependency>

        <!-- PostgreSQL -->
        <dependency>
            <groupId>org.postgresql</groupId>
            <artifactId>postgresql</artifactId>
            <scope>runtime</scope>
        </dependency>

        <!-- Liquibase -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-liquibase</artifactId>
        </dependency>

        <!-- Validation -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-validation</artifactId>
        </dependency>

        <!-- Consul Discovery -->
        <dependency>
            <groupId>org.springframework.cloud</groupId>
            <artifactId>spring-cloud-starter-consul-discovery</artifactId>
        </dependency>

        <!-- Actuator (для health checks) -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-actuator</artifactId>
        </dependency>

        <!-- OpenAPI/Swagger -->
        <dependency>
            <groupId>org.springdoc</groupId>
            <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
            <version>3.0.1</version>
        </dependency>

        <!-- Lombok -->
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <optional>true</optional>
        </dependency>

        <!-- Test -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>

    <dependencyManagement>
        <dependencies>
            <dependency>
                <groupId>org.springframework.cloud</groupId>
                <artifactId>spring-cloud-dependencies</artifactId>
                <version>${spring-cloud.version}</version>
                <type>pom</type>
                <scope>import</scope>
            </dependency>
        </dependencies>
    </dependencyManagement>

    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
                <configuration>
                    <excludes>
                        <exclude>
                            <groupId>org.projectlombok</groupId>
                            <artifactId>lombok</artifactId>
                        </exclude>
                    </excludes>
                </configuration>
            </plugin>
        </plugins>
    </build>
</project>
```

### 2.2 application.yml

```yaml
server:
  port: 8081

spring:
  application:
    name: user-service

  datasource:
    url: jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5433}/user_db
    username: ${DB_USER:admin}
    password: ${DB_PASSWORD:admin}
    driver-class-name: org.postgresql.Driver

  jpa:
    hibernate:
      ddl-auto: validate
    show-sql: false
    properties:
      hibernate:
        format_sql: true
        dialect: org.hibernate.dialect.PostgreSQLDialect

  liquibase:
    change-log: classpath:db/changelog/db.changelog-master.yaml
    enabled: true

  cloud:
    consul:
      host: ${CONSUL_HOST:localhost}
      port: ${CONSUL_PORT:8500}
      discovery:
        service-name: user-service
        health-check-path: /actuator/health
        health-check-interval: 10s
        instance-id: ${spring.application.name}:${random.uuid}

management:
  endpoints:
    web:
      exposure:
        include: health,info
  endpoint:
    health:
      show-details: always

logging:
  level:
    kg.ademity.user: DEBUG
```

### 2.3 Main Application

```java
package kg.ademity.user;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
public class UserServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(UserServiceApplication.class, args);
    }
}
```

### 2.4 Entities

#### User.java
```java
package kg.ademity.user.user.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "users")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false)
    private String password;

    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private UserProfile profile;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<kg.ademity.user.account.entity.Account> accounts = new ArrayList<>();

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public void setProfile(UserProfile profile) {
        this.profile = profile;
        if (profile != null) {
            profile.setUser(this);
        }
    }

    public void addAccount(kg.ademity.user.account.entity.Account account) {
        accounts.add(account);
        account.setUser(this);
    }

    public void removeAccount(kg.ademity.user.account.entity.Account account) {
        accounts.remove(account);
        account.setUser(null);
    }
}
```

#### UserProfile.java
```java
package kg.ademity.user.user.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "user_profiles")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", unique = true, nullable = false)
    private User user;

    private String firstName;
    private String lastName;

    @Column(nullable = false, unique = true)
    private String email;

    private String phone;
    private LocalDate dateOfBirth;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
```

#### Account.java
```java
package kg.ademity.user.account.entity;

import jakarta.persistence.*;
import kg.ademity.user.user.entity.User;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "accounts")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, unique = true)
    private String accountNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AccountType accountType;

    @Builder.Default
    private BigDecimal balance = BigDecimal.ZERO;

    @Builder.Default
    private String currency = "USD";

    @Builder.Default
    private Boolean isActive = true;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    /**
     * Debit (списание) с проверкой баланса.
     */
    public void debit(BigDecimal amount) {
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        if (balance.compareTo(amount) < 0) {
            throw new IllegalStateException("Insufficient funds");
        }
        balance = balance.subtract(amount);
    }

    /**
     * Credit (пополнение).
     */
    public void credit(BigDecimal amount) {
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        balance = balance.add(amount);
    }
}
```

#### AccountType.java
```java
package kg.ademity.user.account.entity;

public enum AccountType {
    CHECKING,
    SAVINGS,
    CREDIT
}
```

### 2.5 Repositories

#### UserRepository.java
```java
package kg.ademity.user.user.repo;

import kg.ademity.user.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByUsername(String username);
    boolean existsByUsername(String username);
}
```

#### UserProfileRepository.java
```java
package kg.ademity.user.user.repo;

import kg.ademity.user.user.entity.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserProfileRepository extends JpaRepository<UserProfile, UUID> {
    Optional<UserProfile> findByUserId(UUID userId);
    boolean existsByEmail(String email);
}
```

#### AccountRepository.java
```java
package kg.ademity.user.account.repo;

import kg.ademity.user.account.entity.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountRepository extends JpaRepository<Account, UUID> {

    List<Account> findByUserId(UUID userId);

    Optional<Account> findByAccountNumber(String accountNumber);

    boolean existsByAccountNumber(String accountNumber);

    /**
     * Генерация номера аккаунта через DB sequence.
     */
    @Query(value = "SELECT CONCAT(TO_CHAR(CURRENT_DATE, 'YYYYMMDD'), " +
            "LPAD(CAST(nextval('account_number_seq') AS VARCHAR), 6, '0'))",
            nativeQuery = true)
    String nextAccountNumber();

    /**
     * Атомарное списание с проверкой баланса.
     * Возвращает 1 если успешно, 0 если недостаточно средств.
     */
    @Modifying
    @Query(value = """
            UPDATE accounts
            SET balance = balance - :amount, updated_at = CURRENT_TIMESTAMP
            WHERE id = :accountId AND balance >= :amount AND is_active = true
            """, nativeQuery = true)
    int debitAtomic(@Param("accountId") UUID accountId, @Param("amount") BigDecimal amount);

    /**
     * Атомарное пополнение.
     */
    @Modifying
    @Query(value = """
            UPDATE accounts
            SET balance = balance + :amount, updated_at = CURRENT_TIMESTAMP
            WHERE id = :accountId AND is_active = true
            """, nativeQuery = true)
    int creditAtomic(@Param("accountId") UUID accountId, @Param("amount") BigDecimal amount);
}
```

### 2.6 DTOs

#### User DTOs

```java
// CreateUserRequest.java
package kg.ademity.user.user.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotBlank(message = "Username is required")
        @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
        String username,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 100, message = "Password must be at least 8 characters")
        String password
) {}
```

```java
// UpdateUserProfileRequest.java
package kg.ademity.user.user.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

public record UpdateUserProfileRequest(
        String firstName,
        String lastName,

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        String email,

        String phone,
        LocalDate dateOfBirth
) {}
```

```java
// UserResponse.java
package kg.ademity.user.user.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String username,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
```

```java
// UserProfileResponse.java
package kg.ademity.user.user.dto.response;

import kg.ademity.user.user.entity.UserProfile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record UserProfileResponse(
        UUID id,
        UUID userId,
        String firstName,
        String lastName,
        String email,
        String phone,
        LocalDate dateOfBirth,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static UserProfileResponse from(UserProfile profile) {
        return new UserProfileResponse(
                profile.getId(),
                profile.getUser().getId(),
                profile.getFirstName(),
                profile.getLastName(),
                profile.getEmail(),
                profile.getPhone(),
                profile.getDateOfBirth(),
                profile.getCreatedAt(),
                profile.getUpdatedAt()
        );
    }
}
```

#### Account DTOs

```java
// AccountCreateRequest.java
package kg.ademity.user.account.dto.request;

import jakarta.validation.constraints.NotNull;
import kg.ademity.user.account.entity.AccountType;

public record AccountCreateRequest(
        @NotNull(message = "Account type is required")
        AccountType accountType,

        String currency
) {}
```

```java
// AccountDepositRequest.java
package kg.ademity.user.account.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record AccountDepositRequest(
        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
        BigDecimal amount
) {}
```

```java
// AccountWithdrawRequest.java
package kg.ademity.user.account.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record AccountWithdrawRequest(
        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
        BigDecimal amount
) {}
```

```java
// AccountResponse.java
package kg.ademity.user.account.dto.response;

import kg.ademity.user.account.entity.AccountType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record AccountResponse(
        UUID id,
        UUID userId,
        String accountNumber,
        AccountType accountType,
        BigDecimal balance,
        String currency,
        Boolean isActive,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
```

```java
// DebitCreditRequest.java (НОВЫЙ - для Feign)
package kg.ademity.user.account.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record DebitCreditRequest(
        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
        BigDecimal amount
) {}
```

```java
// DebitCreditResponse.java (НОВЫЙ - для Feign)
package kg.ademity.user.account.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record DebitCreditResponse(
        UUID accountId,
        BigDecimal newBalance,
        boolean success,
        String message
) {}
```

### 2.7 Mappers

```java
// UserMapper.java
package kg.ademity.user.user.mapper;

import kg.ademity.user.user.dto.response.UserResponse;
import kg.ademity.user.user.entity.User;
import org.springframework.stereotype.Component;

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

```java
// UserProfileMapper.java
package kg.ademity.user.user.mapper;

import kg.ademity.user.user.dto.response.UserProfileResponse;
import kg.ademity.user.user.entity.UserProfile;
import org.springframework.stereotype.Component;

@Component
public class UserProfileMapper {
    public UserProfileResponse from(UserProfile profile) {
        return UserProfileResponse.from(profile);
    }
}
```

```java
// AccountMapper.java
package kg.ademity.user.account.mapper;

import kg.ademity.user.account.dto.response.AccountResponse;
import kg.ademity.user.account.entity.Account;
import org.springframework.stereotype.Component;

@Component
public class AccountMapper {
    public AccountResponse from(Account account) {
        return new AccountResponse(
                account.getId(),
                account.getUser().getId(),
                account.getAccountNumber(),
                account.getAccountType(),
                account.getBalance(),
                account.getCurrency(),
                account.getIsActive(),
                account.getCreatedAt(),
                account.getUpdatedAt()
        );
    }
}
```

### 2.8 Services

#### UserService.java
```java
package kg.ademity.user.user.service;

import jakarta.persistence.EntityNotFoundException;
import kg.ademity.user.user.dto.request.CreateUserRequest;
import kg.ademity.user.user.dto.response.UserResponse;
import kg.ademity.user.user.entity.User;
import kg.ademity.user.user.mapper.UserMapper;
import kg.ademity.user.user.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    public UserResponse getUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + userId));
        return userMapper.from(user);
    }

    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new IllegalArgumentException("Username already exists: " + request.username());
        }

        User user = User.builder()
                .username(request.username())
                .password(request.password()) // TODO: BCrypt в production
                .build();

        User saved = userRepository.save(user);
        return userMapper.from(saved);
    }

    @Transactional
    public void deleteUser(UUID userId) {
        if (!userRepository.existsById(userId)) {
            throw new EntityNotFoundException("User not found: " + userId);
        }
        userRepository.deleteById(userId);
    }

    public boolean existsById(UUID userId) {
        return userRepository.existsById(userId);
    }
}
```

#### UserProfileService.java
```java
package kg.ademity.user.user.service;

import jakarta.persistence.EntityNotFoundException;
import kg.ademity.user.user.dto.request.UpdateUserProfileRequest;
import kg.ademity.user.user.dto.response.UserProfileResponse;
import kg.ademity.user.user.entity.User;
import kg.ademity.user.user.entity.UserProfile;
import kg.ademity.user.user.mapper.UserProfileMapper;
import kg.ademity.user.user.repo.UserProfileRepository;
import kg.ademity.user.user.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserProfileService {

    private final UserProfileRepository userProfileRepository;
    private final UserRepository userRepository;
    private final UserProfileMapper userProfileMapper;

    public UserProfileResponse getProfile(UUID userId) {
        UserProfile profile = userProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new EntityNotFoundException("Profile not found for user: " + userId));
        return userProfileMapper.from(profile);
    }

    @Transactional
    public UserProfileResponse updateProfile(UUID userId, UpdateUserProfileRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + userId));

        UserProfile profile = userProfileRepository.findByUserId(userId)
                .orElseGet(() -> {
                    UserProfile newProfile = new UserProfile();
                    newProfile.setUser(user);
                    return newProfile;
                });

        // Check email uniqueness if changing
        if (!request.email().equals(profile.getEmail()) &&
                userProfileRepository.existsByEmail(request.email())) {
            throw new IllegalArgumentException("Email already exists: " + request.email());
        }

        profile.setFirstName(request.firstName());
        profile.setLastName(request.lastName());
        profile.setEmail(request.email());
        profile.setPhone(request.phone());
        profile.setDateOfBirth(request.dateOfBirth());

        UserProfile saved = userProfileRepository.save(profile);
        return userProfileMapper.from(saved);
    }
}
```

#### AccountService.java
```java
package kg.ademity.user.account.service;

import jakarta.persistence.EntityNotFoundException;
import kg.ademity.user.account.dto.request.AccountCreateRequest;
import kg.ademity.user.account.dto.request.AccountDepositRequest;
import kg.ademity.user.account.dto.request.AccountWithdrawRequest;
import kg.ademity.user.account.dto.request.DebitCreditRequest;
import kg.ademity.user.account.dto.response.AccountResponse;
import kg.ademity.user.account.dto.response.DebitCreditResponse;
import kg.ademity.user.account.entity.Account;
import kg.ademity.user.account.exception.AccountNotFoundException;
import kg.ademity.user.account.exception.InsufficientFundsException;
import kg.ademity.user.account.mapper.AccountMapper;
import kg.ademity.user.account.repo.AccountRepository;
import kg.ademity.user.user.entity.User;
import kg.ademity.user.user.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class AccountService {

    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    private final AccountMapper accountMapper;

    public List<AccountResponse> getAccountsByUserId(UUID userId) {
        return accountRepository.findByUserId(userId).stream()
                .map(accountMapper::from)
                .toList();
    }

    public AccountResponse getAccount(UUID accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException("Account not found: " + accountId));
        return accountMapper.from(account);
    }

    public boolean existsById(UUID accountId) {
        return accountRepository.existsById(accountId);
    }

    public boolean isActive(UUID accountId) {
        return accountRepository.findById(accountId)
                .map(Account::getIsActive)
                .orElse(false);
    }

    @Transactional
    public AccountResponse createAccount(UUID userId, AccountCreateRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + userId));

        String accountNumber = accountRepository.nextAccountNumber();

        Account account = Account.builder()
                .user(user)
                .accountNumber(accountNumber)
                .accountType(request.accountType())
                .currency(request.currency() != null ? request.currency() : "USD")
                .build();

        Account saved = accountRepository.save(account);
        log.info("Created account {} for user {}", saved.getId(), userId);
        return accountMapper.from(saved);
    }

    @Transactional
    public AccountResponse deposit(UUID accountId, AccountDepositRequest request) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException("Account not found: " + accountId));

        ensureActive(account);
        account.credit(request.amount());

        Account saved = accountRepository.save(account);
        log.info("Deposited {} to account {}", request.amount(), accountId);
        return accountMapper.from(saved);
    }

    @Transactional
    public AccountResponse withdraw(UUID accountId, AccountWithdrawRequest request) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException("Account not found: " + accountId));

        ensureActive(account);

        try {
            account.debit(request.amount());
        } catch (IllegalStateException e) {
            throw new InsufficientFundsException("Insufficient funds in account: " + accountId);
        }

        Account saved = accountRepository.save(account);
        log.info("Withdrew {} from account {}", request.amount(), accountId);
        return accountMapper.from(saved);
    }

    /**
     * Атомарное списание - используется transaction-service через Feign.
     */
    @Transactional
    public DebitCreditResponse debitAtomic(UUID accountId, DebitCreditRequest request) {
        if (!accountRepository.existsById(accountId)) {
            return new DebitCreditResponse(accountId, null, false, "Account not found");
        }

        int updated = accountRepository.debitAtomic(accountId, request.amount());
        if (updated == 0) {
            return new DebitCreditResponse(accountId, null, false, "Insufficient funds or account inactive");
        }

        Account account = accountRepository.findById(accountId).orElseThrow();
        log.info("Atomic debit {} from account {}", request.amount(), accountId);
        return new DebitCreditResponse(accountId, account.getBalance(), true, "Success");
    }

    /**
     * Атомарное пополнение - используется transaction-service через Feign.
     */
    @Transactional
    public DebitCreditResponse creditAtomic(UUID accountId, DebitCreditRequest request) {
        if (!accountRepository.existsById(accountId)) {
            return new DebitCreditResponse(accountId, null, false, "Account not found");
        }

        int updated = accountRepository.creditAtomic(accountId, request.amount());
        if (updated == 0) {
            return new DebitCreditResponse(accountId, null, false, "Account inactive");
        }

        Account account = accountRepository.findById(accountId).orElseThrow();
        log.info("Atomic credit {} to account {}", request.amount(), accountId);
        return new DebitCreditResponse(accountId, account.getBalance(), true, "Success");
    }

    @Transactional
    public void deleteAccount(UUID accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException("Account not found: " + accountId));

        if (account.getBalance().compareTo(java.math.BigDecimal.ZERO) != 0) {
            throw new IllegalStateException("Cannot delete account with non-zero balance");
        }

        accountRepository.delete(account);
        log.info("Deleted account {}", accountId);
    }

    private void ensureActive(Account account) {
        if (!account.getIsActive()) {
            throw new IllegalStateException("Account is inactive: " + account.getId());
        }
    }
}
```

### 2.9 Controllers

#### UserController.java
```java
package kg.ademity.user.user.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kg.ademity.user.user.dto.request.CreateUserRequest;
import kg.ademity.user.user.dto.request.UpdateUserProfileRequest;
import kg.ademity.user.user.dto.response.UserProfileResponse;
import kg.ademity.user.user.dto.response.UserResponse;
import kg.ademity.user.user.service.UserProfileService;
import kg.ademity.user.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "Users", description = "User management")
public class UserController {

    private final UserService userService;
    private final UserProfileService userProfileService;

    @GetMapping("/{userId}")
    @Operation(summary = "Get user by ID")
    public UserResponse getUser(@PathVariable UUID userId) {
        return userService.getUser(userId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create new user")
    public UserResponse createUser(@Valid @RequestBody CreateUserRequest request) {
        return userService.createUser(request);
    }

    @DeleteMapping("/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete user")
    public void deleteUser(@PathVariable UUID userId) {
        userService.deleteUser(userId);
    }

    @GetMapping("/{userId}/profile")
    @Operation(summary = "Get user profile")
    public UserProfileResponse getProfile(@PathVariable UUID userId) {
        return userProfileService.getProfile(userId);
    }

    @PutMapping("/{userId}/profile")
    @Operation(summary = "Update user profile")
    public UserProfileResponse updateProfile(
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateUserProfileRequest request) {
        return userProfileService.updateProfile(userId, request);
    }

    @GetMapping("/{userId}/exists")
    @Operation(summary = "Check if user exists (for internal use)")
    public boolean existsById(@PathVariable UUID userId) {
        return userService.existsById(userId);
    }
}
```

#### AccountController.java
```java
package kg.ademity.user.account.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kg.ademity.user.account.dto.request.*;
import kg.ademity.user.account.dto.response.AccountResponse;
import kg.ademity.user.account.dto.response.DebitCreditResponse;
import kg.ademity.user.account.service.AccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
@Tag(name = "Accounts", description = "Account management")
public class AccountController {

    private final AccountService accountService;

    @GetMapping("/user/{userId}")
    @Operation(summary = "Get all accounts for user")
    public List<AccountResponse> getAccountsByUserId(@PathVariable UUID userId) {
        return accountService.getAccountsByUserId(userId);
    }

    @GetMapping("/{accountId}")
    @Operation(summary = "Get account by ID")
    public AccountResponse getAccount(@PathVariable UUID accountId) {
        return accountService.getAccount(accountId);
    }

    @GetMapping("/{accountId}/exists")
    @Operation(summary = "Check if account exists (for internal use)")
    public boolean existsById(@PathVariable UUID accountId) {
        return accountService.existsById(accountId);
    }

    @GetMapping("/{accountId}/active")
    @Operation(summary = "Check if account is active (for internal use)")
    public boolean isActive(@PathVariable UUID accountId) {
        return accountService.isActive(accountId);
    }

    @PostMapping("/user/{userId}")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create new account")
    public AccountResponse createAccount(
            @PathVariable UUID userId,
            @Valid @RequestBody AccountCreateRequest request) {
        return accountService.createAccount(userId, request);
    }

    @PostMapping("/{accountId}/deposit")
    @Operation(summary = "Deposit to account")
    public AccountResponse deposit(
            @PathVariable UUID accountId,
            @Valid @RequestBody AccountDepositRequest request) {
        return accountService.deposit(accountId, request);
    }

    @PostMapping("/{accountId}/withdraw")
    @Operation(summary = "Withdraw from account")
    public AccountResponse withdraw(
            @PathVariable UUID accountId,
            @Valid @RequestBody AccountWithdrawRequest request) {
        return accountService.withdraw(accountId, request);
    }

    /**
     * Атомарное списание - вызывается из transaction-service через Feign.
     */
    @PostMapping("/{accountId}/debit")
    @Operation(summary = "Atomic debit (for transaction-service)")
    public DebitCreditResponse debit(
            @PathVariable UUID accountId,
            @Valid @RequestBody DebitCreditRequest request) {
        return accountService.debitAtomic(accountId, request);
    }

    /**
     * Атомарное пополнение - вызывается из transaction-service через Feign.
     */
    @PostMapping("/{accountId}/credit")
    @Operation(summary = "Atomic credit (for transaction-service)")
    public DebitCreditResponse credit(
            @PathVariable UUID accountId,
            @Valid @RequestBody DebitCreditRequest request) {
        return accountService.creditAtomic(accountId, request);
    }

    @DeleteMapping("/{accountId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete account")
    public void deleteAccount(@PathVariable UUID accountId) {
        accountService.deleteAccount(accountId);
    }
}
```

### 2.10 Exceptions

```java
// AccountNotFoundException.java
package kg.ademity.user.account.exception;

public class AccountNotFoundException extends RuntimeException {
    public AccountNotFoundException(String message) {
        super(message);
    }
}
```

```java
// InsufficientFundsException.java
package kg.ademity.user.account.exception;

public class InsufficientFundsException extends RuntimeException {
    public InsufficientFundsException(String message) {
        super(message);
    }
}
```

### 2.11 Controller Advice

```java
package kg.ademity.user.common;

import jakarta.persistence.EntityNotFoundException;
import kg.ademity.user.account.exception.AccountNotFoundException;
import kg.ademity.user.account.exception.InsufficientFundsException;
import kg.ademity.user.common.dto.ErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(EntityNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleNotFound(EntityNotFoundException e) {
        return new ErrorResponse(404, e.getMessage(), LocalDateTime.now());
    }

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

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleIllegalArgument(IllegalArgumentException e) {
        return new ErrorResponse(400, e.getMessage(), LocalDateTime.now());
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleIllegalState(IllegalStateException e) {
        return new ErrorResponse(400, e.getMessage(), LocalDateTime.now());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleValidation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return new ErrorResponse(400, message, LocalDateTime.now());
    }
}
```

```java
// ErrorResponse.java
package kg.ademity.user.common.dto;

import java.time.LocalDateTime;

public record ErrorResponse(
        int status,
        String message,
        LocalDateTime timestamp
) {}
```

### 2.12 Liquibase Migrations

#### db.changelog-master.yaml
```yaml
databaseChangeLog:
  - include:
      file: db/changelog/changes/v1.0.0-create-users-table.sql
  - include:
      file: db/changelog/changes/v1.1.0-create-user-profiles-table.sql
  - include:
      file: db/changelog/changes/v1.2.0-create-accounts-table.sql
  - include:
      file: db/changelog/changes/v1.3.0-account-number-sequence.sql
```

#### v1.0.0-create-users-table.sql
```sql
--liquibase formatted sql
--changeset ademity:1.0.0-create-users-table

CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP
);

CREATE INDEX idx_users_username ON users(username);
```

#### v1.1.0-create-user-profiles-table.sql
```sql
--liquibase formatted sql
--changeset ademity:1.1.0-create-user-profiles-table

CREATE TABLE user_profiles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    first_name VARCHAR(100),
    last_name VARCHAR(100),
    email VARCHAR(255) NOT NULL UNIQUE,
    phone VARCHAR(20),
    date_of_birth DATE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP
);

CREATE INDEX idx_user_profiles_user_id ON user_profiles(user_id);
CREATE INDEX idx_user_profiles_email ON user_profiles(email);
```

#### v1.2.0-create-accounts-table.sql
```sql
--liquibase formatted sql
--changeset ademity:1.2.0-create-accounts-table

CREATE TABLE accounts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    account_number VARCHAR(20) NOT NULL UNIQUE,
    account_type VARCHAR(20) NOT NULL,
    balance DECIMAL(19, 2) NOT NULL DEFAULT 0.00,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP
);

CREATE INDEX idx_accounts_user_id ON accounts(user_id);
CREATE INDEX idx_accounts_account_number ON accounts(account_number);
```

#### v1.3.0-account-number-sequence.sql
```sql
--liquibase formatted sql
--changeset ademity:1.3.0-account-number-sequence

CREATE SEQUENCE account_number_seq START WITH 1 INCREMENT BY 1;
```

---

## Шаг 3: Transaction Service

### 3.1 pom.xml

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0
         https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>4.0.1</version>
        <relativePath/>
    </parent>

    <groupId>kg.ademity</groupId>
    <artifactId>transaction-service</artifactId>
    <version>1.0.0</version>
    <name>transaction-service</name>
    <description>Transaction and Fraud Detection microservice</description>

    <properties>
        <java.version>21</java.version>
        <spring-cloud.version>2024.0.0</spring-cloud.version>
    </properties>

    <dependencies>
        <!-- Spring Web -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-webmvc</artifactId>
        </dependency>

        <!-- Spring Data JPA -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-data-jpa</artifactId>
        </dependency>

        <!-- PostgreSQL -->
        <dependency>
            <groupId>org.postgresql</groupId>
            <artifactId>postgresql</artifactId>
            <scope>runtime</scope>
        </dependency>

        <!-- Liquibase -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-liquibase</artifactId>
        </dependency>

        <!-- Spring Data Redis (для velocity checks) -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-data-redis</artifactId>
        </dependency>

        <!-- Spring Data MongoDB (для fraud audit) -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-data-mongodb</artifactId>
        </dependency>

        <!-- Validation -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-validation</artifactId>
        </dependency>

        <!-- OpenFeign (для вызовов user-service) -->
        <dependency>
            <groupId>org.springframework.cloud</groupId>
            <artifactId>spring-cloud-starter-openfeign</artifactId>
        </dependency>

        <!-- Consul Discovery -->
        <dependency>
            <groupId>org.springframework.cloud</groupId>
            <artifactId>spring-cloud-starter-consul-discovery</artifactId>
        </dependency>

        <!-- Actuator -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-actuator</artifactId>
        </dependency>

        <!-- OpenAPI/Swagger -->
        <dependency>
            <groupId>org.springdoc</groupId>
            <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
            <version>3.0.1</version>
        </dependency>

        <!-- Lombok -->
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <optional>true</optional>
        </dependency>

        <!-- Test -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>

    <dependencyManagement>
        <dependencies>
            <dependency>
                <groupId>org.springframework.cloud</groupId>
                <artifactId>spring-cloud-dependencies</artifactId>
                <version>${spring-cloud.version}</version>
                <type>pom</type>
                <scope>import</scope>
            </dependency>
        </dependencies>
    </dependencyManagement>

    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
                <configuration>
                    <excludes>
                        <exclude>
                            <groupId>org.projectlombok</groupId>
                            <artifactId>lombok</artifactId>
                        </exclude>
                    </excludes>
                </configuration>
            </plugin>
        </plugins>
    </build>
</project>
```

### 3.2 application.yml

```yaml
server:
  port: 8082

spring:
  application:
    name: transaction-service

  datasource:
    url: jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5434}/transaction_db
    username: ${DB_USER:admin}
    password: ${DB_PASSWORD:admin}
    driver-class-name: org.postgresql.Driver

  jpa:
    hibernate:
      ddl-auto: validate
    show-sql: false
    properties:
      hibernate:
        format_sql: true
        dialect: org.hibernate.dialect.PostgreSQLDialect

  liquibase:
    change-log: classpath:db/changelog/db.changelog-master.yaml
    enabled: true

  data:
    redis:
      host: ${REDIS_HOST:localhost}
      port: ${REDIS_PORT:6379}
      timeout: 2000ms

    mongodb:
      uri: mongodb://${MONGO_HOST:localhost}:${MONGO_PORT:27017}/fraud_db?uuidRepresentation=standard

  cloud:
    consul:
      host: ${CONSUL_HOST:localhost}
      port: ${CONSUL_PORT:8500}
      discovery:
        service-name: transaction-service
        health-check-path: /actuator/health
        health-check-interval: 10s
        instance-id: ${spring.application.name}:${random.uuid}
    openfeign:
      client:
        config:
          default:
            connect-timeout: 5000
            read-timeout: 5000

management:
  endpoints:
    web:
      exposure:
        include: health,info
  endpoint:
    health:
      show-details: always

logging:
  level:
    kg.ademity.transaction: DEBUG

# Fraud Detection configuration
fraud:
  rules:
    critical-amount-threshold: 50000
    large-amount-threshold: 10000
    night-start-hour: 2
    night-end-hour: 5
    high-velocity-threshold: 6
    extreme-velocity-threshold: 11
    velocity-window-minutes: 60
    unusual-amount-multiplier: 3
    unusual-amount-days: 30
  scoring:
    block-threshold: 10
    review-threshold: 5
```

### 3.3 Main Application

```java
package kg.ademity.transaction;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients
public class TransactionServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(TransactionServiceApplication.class, args);
    }
}
```

### 3.4 Feign Client (КЛЮЧЕВОЙ ФАЙЛ)

```java
package kg.ademity.transaction.client;

import kg.ademity.transaction.client.dto.AccountResponse;
import kg.ademity.transaction.client.dto.DebitCreditRequest;
import kg.ademity.transaction.client.dto.DebitCreditResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Feign Client для вызовов user-service.
 * Заменяет прямые обращения к AccountRepository.
 */
@FeignClient(name = "user-service", fallback = AccountClientFallback.class)
public interface AccountClient {

    @GetMapping("/api/accounts/{accountId}")
    AccountResponse getAccount(@PathVariable UUID accountId);

    @GetMapping("/api/accounts/{accountId}/exists")
    boolean existsById(@PathVariable UUID accountId);

    @GetMapping("/api/accounts/{accountId}/active")
    boolean isActive(@PathVariable UUID accountId);

    /**
     * Атомарное списание денег со счёта.
     */
    @PostMapping("/api/accounts/{accountId}/debit")
    DebitCreditResponse debit(
            @PathVariable UUID accountId,
            @RequestBody DebitCreditRequest request);

    /**
     * Атомарное пополнение счёта.
     */
    @PostMapping("/api/accounts/{accountId}/credit")
    DebitCreditResponse credit(
            @PathVariable UUID accountId,
            @RequestBody DebitCreditRequest request);
}
```

```java
// AccountClientFallback.java - fallback при недоступности user-service
package kg.ademity.transaction.client;

import kg.ademity.transaction.client.dto.AccountResponse;
import kg.ademity.transaction.client.dto.DebitCreditRequest;
import kg.ademity.transaction.client.dto.DebitCreditResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Slf4j
public class AccountClientFallback implements AccountClient {

    @Override
    public AccountResponse getAccount(UUID accountId) {
        log.error("Fallback: user-service unavailable, cannot get account {}", accountId);
        return null;
    }

    @Override
    public boolean existsById(UUID accountId) {
        log.error("Fallback: user-service unavailable, cannot check account existence {}", accountId);
        return false;
    }

    @Override
    public boolean isActive(UUID accountId) {
        log.error("Fallback: user-service unavailable, cannot check account active status {}", accountId);
        return false;
    }

    @Override
    public DebitCreditResponse debit(UUID accountId, DebitCreditRequest request) {
        log.error("Fallback: user-service unavailable, cannot debit account {}", accountId);
        return new DebitCreditResponse(accountId, null, false, "Service unavailable");
    }

    @Override
    public DebitCreditResponse credit(UUID accountId, DebitCreditRequest request) {
        log.error("Fallback: user-service unavailable, cannot credit account {}", accountId);
        return new DebitCreditResponse(accountId, null, false, "Service unavailable");
    }
}
```

```java
// Client DTOs (копии из user-service для десериализации)
package kg.ademity.transaction.client.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record AccountResponse(
        UUID id,
        UUID userId,
        String accountNumber,
        String accountType,
        BigDecimal balance,
        String currency,
        Boolean isActive
) {}
```

```java
package kg.ademity.transaction.client.dto;

import java.math.BigDecimal;

public record DebitCreditRequest(BigDecimal amount) {}
```

```java
package kg.ademity.transaction.client.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record DebitCreditResponse(
        UUID accountId,
        BigDecimal newBalance,
        boolean success,
        String message
) {}
```

### 3.5 Transaction Entity

```java
package kg.ademity.transaction.transaction.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "transactions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /**
     * UUID счёта-источника (хранится как обычное поле, НЕ FK).
     * Null для DEPOSIT.
     */
    @Column(name = "from_account_id")
    private UUID fromAccountId;

    /**
     * UUID счёта-получателя (хранится как обычное поле, НЕ FK).
     * Null для WITHDRAWAL.
     */
    @Column(name = "to_account_id")
    private UUID toAccountId;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private TransactionStatus status = TransactionStatus.PENDING;

    private String description;

    private LocalDateTime createdAt;
    private LocalDateTime completedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
```

```java
package kg.ademity.transaction.transaction.entity;

public enum TransactionType {
    TRANSFER,
    DEPOSIT,
    WITHDRAWAL
}
```

```java
package kg.ademity.transaction.transaction.entity;

public enum TransactionStatus {
    PENDING,
    COMPLETED,
    FAILED,
    BLOCKED  // Добавлено для fraud detection
}
```

### 3.6 Transaction Repository

```java
package kg.ademity.transaction.transaction.repo;

import kg.ademity.transaction.transaction.entity.Transaction;
import kg.ademity.transaction.transaction.entity.TransactionStatus;
import kg.ademity.transaction.transaction.entity.TransactionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public interface TransactionRepository extends JpaRepository<Transaction, UUID> {

    @Query("SELECT t FROM Transaction t WHERE t.fromAccountId = :accountId OR t.toAccountId = :accountId ORDER BY t.createdAt DESC")
    Page<Transaction> findByAccountId(@Param("accountId") UUID accountId, Pageable pageable);

    @Query("SELECT t FROM Transaction t WHERE " +
            "(:accountId IS NULL OR t.fromAccountId = :accountId OR t.toAccountId = :accountId) " +
            "AND (:type IS NULL OR t.type = :type) " +
            "AND (:status IS NULL OR t.status = :status) " +
            "AND (:dateFrom IS NULL OR t.createdAt >= :dateFrom) " +
            "AND (:dateTo IS NULL OR t.createdAt <= :dateTo)")
    Page<Transaction> findWithFilters(
            @Param("accountId") UUID accountId,
            @Param("type") TransactionType type,
            @Param("status") TransactionStatus status,
            @Param("dateFrom") LocalDateTime dateFrom,
            @Param("dateTo") LocalDateTime dateTo,
            Pageable pageable);

    /**
     * Проверка наличия предыдущих переводов между счетами.
     * Используется правилом NEW_RECIPIENT.
     */
    @Query("SELECT COUNT(t) > 0 FROM Transaction t " +
            "WHERE t.fromAccountId = :fromAccountId " +
            "AND t.toAccountId = :toAccountId " +
            "AND t.type = 'TRANSFER' " +
            "AND t.status = 'COMPLETED'")
    boolean existsPreviousTransfer(
            @Param("fromAccountId") UUID fromAccountId,
            @Param("toAccountId") UUID toAccountId);

    /**
     * Расчёт средней суммы переводов за период.
     * Используется правилом UNUSUAL_AMOUNT.
     */
    @Query("SELECT AVG(t.amount) FROM Transaction t " +
            "WHERE t.fromAccountId = :accountId " +
            "AND t.type = 'TRANSFER' " +
            "AND t.status = 'COMPLETED' " +
            "AND t.createdAt >= :since")
    BigDecimal calculateAverageTransferAmount(
            @Param("accountId") UUID accountId,
            @Param("since") LocalDateTime since);
}
```

### 3.7 Transaction Service (КЛЮЧЕВОЙ - с Feign вызовами)

```java
package kg.ademity.transaction.transaction.service;

import kg.ademity.transaction.client.AccountClient;
import kg.ademity.transaction.client.dto.AccountResponse;
import kg.ademity.transaction.client.dto.DebitCreditRequest;
import kg.ademity.transaction.client.dto.DebitCreditResponse;
import kg.ademity.transaction.fraud.exception.TransactionBlockedException;
import kg.ademity.transaction.fraud.model.FraudCheckResult;
import kg.ademity.transaction.fraud.model.FraudDecision;
import kg.ademity.transaction.fraud.service.FraudDetectionService;
import kg.ademity.transaction.transaction.dto.request.TransactionDepositRequest;
import kg.ademity.transaction.transaction.dto.request.TransactionWithdrawRequest;
import kg.ademity.transaction.transaction.dto.request.TransferRequest;
import kg.ademity.transaction.transaction.dto.response.TransactionResponse;
import kg.ademity.transaction.transaction.entity.Transaction;
import kg.ademity.transaction.transaction.entity.TransactionStatus;
import kg.ademity.transaction.transaction.entity.TransactionType;
import kg.ademity.transaction.transaction.exception.AccountNotFoundException;
import kg.ademity.transaction.transaction.exception.InsufficientFundsException;
import kg.ademity.transaction.transaction.exception.SameAccountTransferException;
import kg.ademity.transaction.transaction.mapper.TransactionMapper;
import kg.ademity.transaction.transaction.repo.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class TransactionServiceImpl implements TransactionService {

    private final TransactionRepository transactionRepository;
    private final TransactionMapper transactionMapper;
    private final AccountClient accountClient;  // Feign вместо прямого Repository
    private final FraudDetectionService fraudDetectionService;

    @Override
    @Transactional
    public TransactionResponse transfer(TransferRequest request) {
        log.info("Processing transfer: {} -> {}, amount: {}",
                request.fromAccountId(), request.toAccountId(), request.amount());

        // Валидация: нельзя переводить самому себе
        if (request.fromAccountId().equals(request.toAccountId())) {
            throw new SameAccountTransferException("Cannot transfer to the same account");
        }

        // Проверка существования счетов через Feign
        validateAccountExists(request.fromAccountId());
        validateAccountExists(request.toAccountId());
        validateAccountActive(request.fromAccountId());
        validateAccountActive(request.toAccountId());

        // Генерируем ID транзакции заранее для fraud check
        UUID transactionId = UUID.randomUUID();

        // FRAUD CHECK
        FraudCheckResult fraudResult = fraudDetectionService.checkTransaction(
                transactionId,
                request.fromAccountId(),
                request.toAccountId(),
                request.amount()
        );

        if (fraudResult.decision() == FraudDecision.BLOCKED) {
            // Сохраняем транзакцию как BLOCKED
            Transaction blockedTx = Transaction.builder()
                    .id(transactionId)
                    .fromAccountId(request.fromAccountId())
                    .toAccountId(request.toAccountId())
                    .amount(request.amount())
                    .type(TransactionType.TRANSFER)
                    .status(TransactionStatus.BLOCKED)
                    .description(request.description())
                    .build();
            transactionRepository.save(blockedTx);

            throw new TransactionBlockedException(fraudResult);
        }

        // Если MANUAL_REVIEW - пока пропускаем (можно добавить логику позже)
        // В production: создавать транзакцию в статусе PENDING_REVIEW

        // Атомарное списание через Feign
        DebitCreditResponse debitResult = accountClient.debit(
                request.fromAccountId(),
                new DebitCreditRequest(request.amount())
        );

        if (!debitResult.success()) {
            throw new InsufficientFundsException(
                    "Failed to debit account: " + debitResult.message());
        }

        // Атомарное пополнение через Feign
        DebitCreditResponse creditResult = accountClient.credit(
                request.toAccountId(),
                new DebitCreditRequest(request.amount())
        );

        if (!creditResult.success()) {
            // Rollback: возвращаем деньги на исходный счёт
            log.error("Credit failed, rolling back debit for account {}", request.fromAccountId());
            accountClient.credit(request.fromAccountId(), new DebitCreditRequest(request.amount()));
            throw new RuntimeException("Failed to credit account: " + creditResult.message());
        }

        // Создаём запись о транзакции
        Transaction transaction = Transaction.builder()
                .id(transactionId)
                .fromAccountId(request.fromAccountId())
                .toAccountId(request.toAccountId())
                .amount(request.amount())
                .type(TransactionType.TRANSFER)
                .status(TransactionStatus.COMPLETED)
                .description(request.description())
                .completedAt(LocalDateTime.now())
                .build();

        Transaction saved = transactionRepository.save(transaction);
        log.info("Transfer completed: {}", saved.getId());

        return transactionMapper.from(saved);
    }

    @Override
    @Transactional
    public TransactionResponse deposit(TransactionDepositRequest request) {
        log.info("Processing deposit to {}, amount: {}", request.toAccountId(), request.amount());

        validateAccountExists(request.toAccountId());
        validateAccountActive(request.toAccountId());

        DebitCreditResponse creditResult = accountClient.credit(
                request.toAccountId(),
                new DebitCreditRequest(request.amount())
        );

        if (!creditResult.success()) {
            throw new RuntimeException("Failed to deposit: " + creditResult.message());
        }

        Transaction transaction = Transaction.builder()
                .fromAccountId(null)
                .toAccountId(request.toAccountId())
                .amount(request.amount())
                .type(TransactionType.DEPOSIT)
                .status(TransactionStatus.COMPLETED)
                .description(request.description())
                .completedAt(LocalDateTime.now())
                .build();

        Transaction saved = transactionRepository.save(transaction);
        log.info("Deposit completed: {}", saved.getId());

        return transactionMapper.from(saved);
    }

    @Override
    @Transactional
    public TransactionResponse withdraw(TransactionWithdrawRequest request) {
        log.info("Processing withdrawal from {}, amount: {}", request.fromAccountId(), request.amount());

        validateAccountExists(request.fromAccountId());
        validateAccountActive(request.fromAccountId());

        DebitCreditResponse debitResult = accountClient.debit(
                request.fromAccountId(),
                new DebitCreditRequest(request.amount())
        );

        if (!debitResult.success()) {
            throw new InsufficientFundsException(
                    "Failed to withdraw: " + debitResult.message());
        }

        Transaction transaction = Transaction.builder()
                .fromAccountId(request.fromAccountId())
                .toAccountId(null)
                .amount(request.amount())
                .type(TransactionType.WITHDRAWAL)
                .status(TransactionStatus.COMPLETED)
                .description(request.description())
                .completedAt(LocalDateTime.now())
                .build();

        Transaction saved = transactionRepository.save(transaction);
        log.info("Withdrawal completed: {}", saved.getId());

        return transactionMapper.from(saved);
    }

    @Override
    public TransactionResponse getTransaction(UUID transactionId) {
        Transaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new RuntimeException("Transaction not found: " + transactionId));
        return transactionMapper.from(transaction);
    }

    private void validateAccountExists(UUID accountId) {
        if (!accountClient.existsById(accountId)) {
            throw new AccountNotFoundException("Account not found: " + accountId);
        }
    }

    private void validateAccountActive(UUID accountId) {
        if (!accountClient.isActive(accountId)) {
            throw new IllegalStateException("Account is inactive: " + accountId);
        }
    }
}
```

### 3.8 Fraud Detection (полностью переносим из монолита)

Все файлы fraud домена переносятся без изменений, кроме пакета:
- Было: `kg.ademity.jbank_api.fraud`
- Стало: `kg.ademity.transaction.fraud`

#### FraudRuleType.java (централизованные score)
```java
package kg.ademity.transaction.fraud.model;

import lombok.Getter;

@Getter
public enum FraudRuleType {
    CRITICAL_AMOUNT(10, RiskLevel.CRITICAL),
    NIGHT_TRANSACTION(3, RiskLevel.MEDIUM),
    EXTREME_VELOCITY(10, RiskLevel.CRITICAL),
    HIGH_VELOCITY(3, RiskLevel.MEDIUM),
    ROUND_AMOUNT(3, RiskLevel.MEDIUM),
    NEW_RECIPIENT(1, RiskLevel.LOW),
    LARGE_AMOUNT(1, RiskLevel.LOW),
    UNUSUAL_AMOUNT(1, RiskLevel.LOW);

    private final int score;
    private final RiskLevel riskLevel;

    FraudRuleType(int score, RiskLevel riskLevel) {
        this.score = score;
        this.riskLevel = riskLevel;
    }
}
```

Остальные файлы fraud:
- `RiskLevel.java`
- `FraudDecision.java`
- `RuleResult.java`
- `FraudCheckResult.java`
- `FraudRule.java` (interface)
- Все 8 правил: `CriticalAmountRule`, `NightTransactionRule`, `ExtremeVelocityRule`, `HighVelocityRule`, `RoundAmountRule`, `NewRecipientRule`, `LargeAmountRule`, `UnusualAmountRule`
- `FraudProperties.java`
- `RedisConfig.java`
- `VelocityService.java`
- `FraudDetectionService.java`
- `FraudAdminService.java`
- `FraudCheckDocument.java`
- `FraudCheckRepository.java`
- `FraudAdminController.java`
- DTOs: `ReviewRequest`, `FraudCheckResponse`, `FraudStatisticsResponse`, `FraudErrorResponse`
- `TransactionBlockedException.java`

**Важные изменения в правилах, использующих TransactionRepository:**

```java
// NewRecipientRule.java - используем локальный TransactionRepository
package kg.ademity.transaction.fraud.rule;

import kg.ademity.transaction.fraud.model.FraudRuleType;
import kg.ademity.transaction.fraud.model.RuleResult;
import kg.ademity.transaction.transaction.repo.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Component
@Slf4j
@RequiredArgsConstructor
public class NewRecipientRule implements FraudRule {

    private final TransactionRepository transactionRepository;

    @Override
    public FraudRuleType getRuleType() {
        return FraudRuleType.NEW_RECIPIENT;
    }

    @Override
    public RuleResult evaluate(UUID fromAccountId, UUID toAccountId, BigDecimal amount, LocalDateTime timestamp) {
        boolean hasPreviousTransfer = transactionRepository.existsPreviousTransfer(fromAccountId, toAccountId);

        if (!hasPreviousTransfer) {
            String description = String.format(
                    "First transfer from account %s to account %s",
                    fromAccountId, toAccountId
            );
            log.info("NEW_RECIPIENT rule triggered: {}", description);
            return RuleResult.triggered(FraudRuleType.NEW_RECIPIENT, description);
        }

        return RuleResult.notTriggered(FraudRuleType.NEW_RECIPIENT);
    }
}
```

### 3.9 Liquibase Migrations для transaction-service

#### db.changelog-master.yaml
```yaml
databaseChangeLog:
  - include:
      file: db/changelog/changes/v1.0.0-create-transactions-table.sql
```

#### v1.0.0-create-transactions-table.sql
```sql
--liquibase formatted sql
--changeset ademity:1.0.0-create-transactions-table

CREATE TABLE transactions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    from_account_id UUID,  -- Нет FK! Просто UUID ссылка
    to_account_id UUID,    -- Нет FK! Просто UUID ссылка
    amount NUMERIC(19, 4) NOT NULL,
    type VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    description TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP,
    CONSTRAINT chk_accounts CHECK (from_account_id IS NOT NULL OR to_account_id IS NOT NULL),
    CONSTRAINT chk_transaction_accounts_by_type CHECK (
        (type = 'TRANSFER' AND from_account_id IS NOT NULL AND to_account_id IS NOT NULL)
        OR (type = 'DEPOSIT' AND from_account_id IS NULL AND to_account_id IS NOT NULL)
        OR (type = 'WITHDRAWAL' AND from_account_id IS NOT NULL AND to_account_id IS NULL)
    )
);

CREATE INDEX idx_transactions_from_account ON transactions(from_account_id);
CREATE INDEX idx_transactions_to_account ON transactions(to_account_id);
CREATE INDEX idx_transactions_created_at ON transactions(created_at DESC);
CREATE INDEX idx_transactions_status ON transactions(status);
```

---

## Шаг 4: Feign Client интеграция

### 4.1 Как работает связь сервисов

```
┌─────────────────────┐     Feign/HTTP      ┌─────────────────────┐
│  transaction-service │ ─────────────────► │    user-service      │
│                     │                     │                     │
│  POST /transfer     │  GET /accounts/{id} │  AccountController   │
│  TransactionService │  POST /debit        │  AccountService      │
│         ▼           │  POST /credit       │         ▼           │
│    AccountClient    │ ◄───────────────── │  AccountRepository   │
│      (Feign)        │     Response        │    (PostgreSQL)      │
└─────────────────────┘                     └─────────────────────┘
         │                                           │
         ▼                                           ▼
   PostgreSQL                                  PostgreSQL
  (transaction_db)                             (user_db)
```

### 4.2 Порядок вызовов при transfer

1. **Client** → `POST /api/transactions/transfer`
2. **TransactionService** валидирует входные данные
3. **TransactionService** → `AccountClient.existsById(fromAccountId)` → **user-service**
4. **TransactionService** → `AccountClient.existsById(toAccountId)` → **user-service**
5. **TransactionService** → `AccountClient.isActive(fromAccountId)` → **user-service**
6. **TransactionService** → `AccountClient.isActive(toAccountId)` → **user-service**
7. **TransactionService** → `FraudDetectionService.checkTransaction(...)` (локально)
8. Если fraud check прошёл:
   - **TransactionService** → `AccountClient.debit(fromAccountId, amount)` → **user-service**
   - **TransactionService** → `AccountClient.credit(toAccountId, amount)` → **user-service**
9. **TransactionService** сохраняет Transaction в локальную БД

---

## Шаг 5: Docker инфраструктура

### 5.1 Dockerfile для user-service

```dockerfile
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# Добавляем wait-for-it для ожидания БД
RUN apk add --no-cache bash curl

COPY target/user-service-1.0.0.jar app.jar

# Health check
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
    CMD curl -f http://localhost:8081/actuator/health || exit 1

EXPOSE 8081

ENTRYPOINT ["java", "-jar", "app.jar"]
```

### 5.2 Dockerfile для transaction-service

```dockerfile
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

RUN apk add --no-cache bash curl

COPY target/transaction-service-1.0.0.jar app.jar

HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
    CMD curl -f http://localhost:8082/actuator/health || exit 1

EXPOSE 8082

ENTRYPOINT ["java", "-jar", "app.jar"]
```

### 5.3 docker-compose.yml (ПОЛНЫЙ)

```yaml
version: '3.8'

services:
  # ============ INFRASTRUCTURE ============

  consul:
    image: consul:1.15
    container_name: jbank-consul
    ports:
      - "8500:8500"
    command: agent -server -ui -node=server-1 -bootstrap-expect=1 -client=0.0.0.0
    networks:
      - jbank-network
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:8500/v1/status/leader"]
      interval: 10s
      timeout: 5s
      retries: 5

  # ============ DATABASES ============

  postgres-user:
    image: postgres:16-alpine
    container_name: jbank-postgres-user
    environment:
      POSTGRES_DB: user_db
      POSTGRES_USER: admin
      POSTGRES_PASSWORD: admin
    ports:
      - "5433:5432"
    volumes:
      - postgres_user_data:/var/lib/postgresql/data
    networks:
      - jbank-network
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U admin -d user_db"]
      interval: 10s
      timeout: 5s
      retries: 5

  postgres-transaction:
    image: postgres:16-alpine
    container_name: jbank-postgres-transaction
    environment:
      POSTGRES_DB: transaction_db
      POSTGRES_USER: admin
      POSTGRES_PASSWORD: admin
    ports:
      - "5434:5432"
    volumes:
      - postgres_transaction_data:/var/lib/postgresql/data
    networks:
      - jbank-network
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U admin -d transaction_db"]
      interval: 10s
      timeout: 5s
      retries: 5

  redis:
    image: redis:7-alpine
    container_name: jbank-redis
    ports:
      - "6379:6379"
    volumes:
      - redis_data:/data
    networks:
      - jbank-network
    healthcheck:
      test: ["CMD", "redis-cli", "ping"]
      interval: 10s
      timeout: 5s
      retries: 5

  mongodb:
    image: mongo:7
    container_name: jbank-mongodb
    ports:
      - "27017:27017"
    environment:
      MONGO_INITDB_DATABASE: fraud_db
    volumes:
      - mongodb_data:/data/db
    networks:
      - jbank-network
    healthcheck:
      test: ["CMD", "mongosh", "--eval", "db.adminCommand('ping')"]
      interval: 10s
      timeout: 5s
      retries: 5

  # ============ SERVICES ============

  user-service:
    build:
      context: ./user-service
      dockerfile: Dockerfile
    container_name: jbank-user-service
    ports:
      - "8081:8081"
    environment:
      DB_HOST: postgres-user
      DB_PORT: 5432
      DB_USER: admin
      DB_PASSWORD: admin
      CONSUL_HOST: consul
      CONSUL_PORT: 8500
    depends_on:
      postgres-user:
        condition: service_healthy
      consul:
        condition: service_healthy
    networks:
      - jbank-network
    labels:
      - "traefik.enable=true"
      - "traefik.http.routers.user-service.rule=PathPrefix(`/api/users`) || PathPrefix(`/api/accounts`)"
      - "traefik.http.services.user-service.loadbalancer.server.port=8081"

  transaction-service:
    build:
      context: ./transaction-service
      dockerfile: Dockerfile
    container_name: jbank-transaction-service
    ports:
      - "8082:8082"
    environment:
      DB_HOST: postgres-transaction
      DB_PORT: 5432
      DB_USER: admin
      DB_PASSWORD: admin
      REDIS_HOST: redis
      REDIS_PORT: 6379
      MONGO_HOST: mongodb
      MONGO_PORT: 27017
      CONSUL_HOST: consul
      CONSUL_PORT: 8500
    depends_on:
      postgres-transaction:
        condition: service_healthy
      redis:
        condition: service_healthy
      mongodb:
        condition: service_healthy
      consul:
        condition: service_healthy
      user-service:
        condition: service_started
    networks:
      - jbank-network
    labels:
      - "traefik.enable=true"
      - "traefik.http.routers.transaction-service.rule=PathPrefix(`/api/transactions`) || PathPrefix(`/api/admin/fraud`)"
      - "traefik.http.services.transaction-service.loadbalancer.server.port=8082"

  # ============ API GATEWAY ============

  traefik:
    image: traefik:v2.10
    container_name: jbank-traefik
    command:
      - "--api.dashboard=true"
      - "--api.insecure=true"
      - "--providers.docker=true"
      - "--providers.docker.exposedbydefault=false"
      - "--entrypoints.web.address=:80"
    ports:
      - "80:80"
      - "8080:8080"  # Dashboard
    volumes:
      - /var/run/docker.sock:/var/run/docker.sock:ro
    networks:
      - jbank-network
    depends_on:
      - user-service
      - transaction-service

volumes:
  postgres_user_data:
  postgres_transaction_data:
  redis_data:
  mongodb_data:

networks:
  jbank-network:
    driver: bridge
```

---

## Шаг 6: API Gateway (Traefik)

### 6.1 Роутинг через labels

В `docker-compose.yml` роутинг настроен через labels:

| Path Prefix | Service |
|-------------|---------|
| `/api/users/*` | user-service:8081 |
| `/api/accounts/*` | user-service:8081 |
| `/api/transactions/*` | transaction-service:8082 |
| `/api/admin/fraud/*` | transaction-service:8082 |

### 6.2 Traefik Dashboard

После запуска доступен по адресу: http://localhost:8080

Здесь видно:
- Зарегистрированные роутеры
- Сервисы и их health status
- Middleware (если настроены)

### 6.3 Единая точка входа

```
Client → http://localhost (Traefik:80)
           │
           ├─► /api/users/...        → user-service:8081
           ├─► /api/accounts/...     → user-service:8081
           ├─► /api/transactions/... → transaction-service:8082
           └─► /api/admin/fraud/...  → transaction-service:8082
```

---

## Шаг 7: Тестирование

### 7.1 Сборка проектов

```bash
cd jbank-microservices/user-service
mvn clean package -DskipTests

cd ../transaction-service
mvn clean package -DskipTests
```

### 7.2 Запуск инфраструктуры

```bash
cd jbank-microservices
docker-compose up -d consul postgres-user postgres-transaction redis mongodb

# Подождать 30 сек пока всё поднимется
sleep 30

# Проверить статус
docker-compose ps
```

### 7.3 Запуск сервисов

```bash
docker-compose up -d user-service transaction-service traefik

# Проверить логи
docker-compose logs -f user-service
docker-compose logs -f transaction-service
```

### 7.4 Проверка Consul UI

Открыть http://localhost:8500

Должны быть видны:
- `user-service` (healthy)
- `transaction-service` (healthy)

### 7.5 Тестовые запросы

```bash
# 1. Создать пользователя
curl -X POST http://localhost/api/users \
  -H "Content-Type: application/json" \
  -d '{"username": "john_doe", "password": "password123"}'

# Ответ: {"id": "uuid-1", "username": "john_doe", ...}

# 2. Создать аккаунт
curl -X POST http://localhost/api/accounts/user/{user-id} \
  -H "Content-Type: application/json" \
  -d '{"accountType": "CHECKING"}'

# Ответ: {"id": "account-uuid-1", "accountNumber": "20260126000001", "balance": 0, ...}

# 3. Пополнить аккаунт
curl -X POST http://localhost/api/accounts/{account-id}/deposit \
  -H "Content-Type: application/json" \
  -d '{"amount": 10000}'

# 4. Создать второго пользователя и аккаунт (аналогично)

# 5. Сделать перевод
curl -X POST http://localhost/api/transactions/transfer \
  -H "Content-Type: application/json" \
  -d '{
    "fromAccountId": "account-uuid-1",
    "toAccountId": "account-uuid-2",
    "amount": 1000,
    "description": "Test transfer"
  }'

# Ответ: {"id": "tx-uuid", "status": "COMPLETED", ...}

# 6. Проверить fraud detection - перевод >= 50000
curl -X POST http://localhost/api/transactions/transfer \
  -H "Content-Type: application/json" \
  -d '{
    "fromAccountId": "account-uuid-1",
    "toAccountId": "account-uuid-2",
    "amount": 60000
  }'

# Ответ: 403 Forbidden с деталями fraud check
```

### 7.6 Проверка fraud admin API

```bash
# Статистика за последний месяц
curl http://localhost/api/admin/fraud/statistics/last-month

# Транзакции на ревью
curl http://localhost/api/admin/fraud/pending
```

---

## Чеклист готовности

### Инфраструктура
- [ ] Consul UI показывает оба сервиса как healthy
- [ ] Traefik Dashboard показывает все роутеры
- [ ] Все 5 контейнеров БД/инфраструктуры running

### user-service
- [ ] `GET /api/users/{id}` работает
- [ ] `POST /api/users` создаёт пользователя
- [ ] `POST /api/accounts/user/{id}` создаёт аккаунт
- [ ] `POST /api/accounts/{id}/deposit` работает
- [ ] `POST /api/accounts/{id}/debit` возвращает корректный ответ
- [ ] `POST /api/accounts/{id}/credit` возвращает корректный ответ
- [ ] Swagger UI: http://localhost:8081/swagger-ui.html

### transaction-service
- [ ] `POST /api/transactions/transfer` работает через Feign
- [ ] `POST /api/transactions/deposit` работает
- [ ] `POST /api/transactions/withdraw` работает
- [ ] Fraud detection блокирует суммы >= 50000
- [ ] `GET /api/admin/fraud/statistics/last-month` возвращает данные
- [ ] Swagger UI: http://localhost:8082/swagger-ui.html

### Изоляция данных
- [ ] user-service НЕ имеет доступа к таблице transactions
- [ ] transaction-service НЕ имеет доступа к таблицам users/accounts
- [ ] При остановке user-service, transaction-service возвращает понятную ошибку

---

## Следующие шаги (Фаза 3)

После успешного завершения этой миграции:

1. **Kafka** - асинхронная коммуникация между сервисами
2. **Выделение fraud-service** - отдельный сервис для fraud detection
3. **notification-service** - уведомления о транзакциях
4. **Saga pattern** - для распределённых транзакций
5. **Circuit Breaker** - Resilience4j для устойчивости

---

**Документ создан:** 2026-01-26
**Версия:** 1.0
**Автор:** JBank Development Team
