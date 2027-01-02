package kr.ac.kookmin.stream.redis.support;

import java.time.Duration;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * TTL로 사라지는 키들을 한꺼번에 찾으려고 두는 목록. ZSET 항목에는 TTL이 없어 점수를 만료 시각(epoch ms)으로 두고 넣을 때마다 만료된 항목을 지운다.
 */
@Component
@RequiredArgsConstructor
public class ExpiringIndex {

    private final StringRedisTemplate redisTemplate;

    // MULTI 안에서 부르도록 ops를 받는다. keyTtl은 keyTtlAtLeast로 구한다
    public void add(RedisOperations<String, String> ops, String key, String member, long expiresAtMillis, long nowMillis,
        Duration keyTtl) {
        ops.opsForZSet().add(key, member, expiresAtMillis);
        ops.opsForZSet().removeRangeByScore(key, Double.NEGATIVE_INFINITY, nowMillis);
        ops.expire(key, keyTtl);
    }

    // 만료 설정이 짧아져도 먼저 넣은 항목보다 목록이 먼저 사라지지 않게 TTL을 줄이지 않는다. MULTI 밖에서 읽는다
    public Duration keyTtlAtLeast(String key, Duration ttl) {
        Long currentMillis = redisTemplate.getExpire(key, TimeUnit.MILLISECONDS);
        // getExpire는 키가 없으면 -2, TTL이 없으면 -1을 돌려준다
        if (currentMillis == null || currentMillis <= ttl.toMillis()) {
            return ttl;
        }
        return Duration.ofMillis(currentMillis);
    }

    public Set<String> members(String key) {
        Set<String> members = redisTemplate.opsForZSet().range(key, 0, -1);
        return members == null ? Set.of() : members;
    }

    public void remove(String key, String member) {
        redisTemplate.opsForZSet().remove(key, member);
    }

    public void delete(String key) {
        redisTemplate.delete(key);
    }
}
