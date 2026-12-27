package com.delivery.shared.ratelimit;

import com.delivery.shared.error.ApplicationException;
import com.delivery.shared.error.ErrorCategory;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

/**
 * Counts in Redis, so a limit holds across all servers. While Redis is down nothing is limited, because blocking every
 * user would be worse.
 */
@Component
public class RateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RateLimiter.class);

    /** Adds to the counter, which disappears when the period ends, and returns the new count. */
    private static final RedisScript<Long> ADD = RedisScript.of("""
            local count = redis.call('INCRBY', KEYS[1], ARGV[1])
            if redis.call('PTTL', KEYS[1]) < 0 then
                redis.call('PEXPIRE', KEYS[1], ARGV[2])
            end
            return count
            """, Long.class);

    private final StringRedisTemplate redis;

    RateLimiter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** Counts one use, and fails when it is over the limit. */
    public void use(RateLimit limit, String subject) {
        if (add(1, limit, subject) > limit.maximum()) {
            throw tooManyRequests();
        }
    }

    /** Fails when every use is spent, without counting one. */
    public void requireRemaining(RateLimit limit, String subject) {
        if (add(0, limit, subject) >= limit.maximum()) {
            throw tooManyRequests();
        }
    }

    private long add(int uses, RateLimit limit, String subject) {
        try {
            return redis.execute(
                    ADD,
                    List.of("rate-limit:" + limit.name() + ":" + subject),
                    String.valueOf(uses), String.valueOf(limit.period().toMillis()));
        } catch (DataAccessException exception) {
            log.warn("The rate limit {} is not applied", limit.name(), exception);
            return 0;
        }
    }

    private static ApplicationException tooManyRequests() {
        return new ApplicationException(
                ErrorCategory.TOO_MANY_REQUESTS,
                "TOO_MANY_REQUESTS",
                "Too many attempts. Please try again in a minute");
    }
}
