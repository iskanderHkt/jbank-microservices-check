package kg.ademity.transaction_service.fraud.service;

import kg.ademity.transaction_service.fraud.config.FraudProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

/**
 * Service for tracking transaction velocity using Redis.
 * Counts how many transactions an account has made within a time window.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class VelocityService {

    private static final String KEY_PREFIX = "velocity:account:";

    private final RedisTemplate<String, String> redisTemplate;
    private final FraudProperties fraudProperties;

    /**
     * Increments the transaction counter for an account and returns the NEW count.
     * The counter automatically expires after the velocity window (default: 60 minutes).
     *
     * @param accountId The account making the transaction
     * @return The number of transactions in the current window (including this one)
     */
    public int incrementAndGetCount(UUID accountId) {
        String key = KEY_PREFIX + accountId.toString();
        int windowMinutes = fraudProperties.getRules().getVelocityWindowMinutes();

        try {
            // Increment the counter
            Long count = redisTemplate.opsForValue().increment(key);

            // Set expiration only if this is a new key (count == 1)
            // This ensures the window starts from the first transaction
            if (count != null && count == 1) {
                redisTemplate.expire(key, Duration.ofMinutes(windowMinutes));
                log.debug("Created new velocity counter for account {}, expires in {} minutes",
                        accountId, windowMinutes);
            }

            int result = count != null ? count.intValue() : 1;
            log.debug("Velocity count for account {}: {}", accountId, result);
            return result;

        } catch (Exception e) {
            log.error("Failed to increment velocity counter for account {}: {}",
                    accountId, e.getMessage());
            // Return 1 on error - don't block legitimate transactions due to Redis issues
            return 1;
        }
    }

    /**
     * Gets the current transaction count for an account WITHOUT incrementing.
     * Useful for checking velocity before actually recording the transaction.
     *
     * @param accountId The account to check
     * @return The current count (0 if no transactions in window)
     */
    public int getCurrentCount(UUID accountId) {
        String key = KEY_PREFIX + accountId.toString();

        try {
            String value = redisTemplate.opsForValue().get(key);
            return value != null ? Integer.parseInt(value) : 0;
        } catch (Exception e) {
            log.error("Failed to get velocity count for account {}: {}", accountId, e.getMessage());
            return 0;
        }
    }

    /**
     * Resets the velocity counter for an account.
     * Useful for testing or after manual review approval.
     *
     * @param accountId The account to reset
     */
    public void resetCount(UUID accountId) {
        String key = KEY_PREFIX + accountId.toString();
        try {
            redisTemplate.delete(key);
            log.info("Reset velocity counter for account {}", accountId);
        } catch (Exception e) {
            log.error("Failed to reset velocity counter for account {}: {}", accountId, e.getMessage());
        }
    }
}
