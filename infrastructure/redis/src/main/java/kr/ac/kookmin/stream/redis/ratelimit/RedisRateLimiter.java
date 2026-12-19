package kr.ac.kookmin.stream.redis.ratelimit;

import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConfigurationBuilder;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import java.time.Duration;
import java.util.List;
import kr.ac.kookmin.stream.common.RateLimit;
import kr.ac.kookmin.stream.common.RateLimitResult;
import kr.ac.kookmin.stream.common.RateLimiter;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * 키마다 Redis에 토큰 버킷을 둔다. 한도 여러 개는 한 버킷에 함께 걸려, 모두 남아 있어야 허용된다.
 */
@Component
@RequiredArgsConstructor
public class RedisRateLimiter implements RateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RedisRateLimiter.class);

    private final ObjectProvider<ProxyManager<String>> proxyManagerProvider;

    /**
     * Redis에 닿지 못하면 허용한다({@link RateLimiter} 계약). 첫 연결 실패는 빈 생성 예외로, 그 뒤의 장애는 Lettuce·Bucket4j의
     * 명령 예외로 오므로 {@code RuntimeException}을 모두 잡는다.
     */
    @Override
    public RateLimitResult tryConsume(String key, List<RateLimit> limits) {
        try {
            return consume(key, limits);
        } catch (RuntimeException e) {
            log.warn("Redis에 닿지 못해 요청 한도를 확인하지 않고 허용합니다.", e);
            return RateLimitResult.allow();
        }
    }

    private RateLimitResult consume(String key, List<RateLimit> limits) {
        ConsumptionProbe probe = proxyManagerProvider.getObject()
            .getProxy(key, () -> toBucketConfiguration(limits))
            .tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            return RateLimitResult.allow();
        }
        return RateLimitResult.reject(Duration.ofNanos(probe.getNanosToWaitForRefill()));
    }

    // 버킷이 Redis에 없을 때만 불린다. 있으면 저장된 설정을 쓰므로 yml 한도를 바꿔도 버킷이 만료될 때까지는 옛 한도가 걸린다
    private BucketConfiguration toBucketConfiguration(List<RateLimit> limits) {
        ConfigurationBuilder builder = BucketConfiguration.builder();
        limits.forEach(limit -> builder.addLimit(bandwidth -> bandwidth
            .capacity(limit.capacity())
            .refillIntervally(limit.capacity(), limit.period())));
        return builder.build();
    }
}
