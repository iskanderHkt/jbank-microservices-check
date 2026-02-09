package kg.ademity.transaction_service.transaction.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class DailyLimitTracker {

    private static final String KEY_PREFIX = "limits:daily";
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
