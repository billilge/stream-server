package kr.ac.kookmin.stream.redis.ratelimit;

import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConfigurationBuilder;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.TimeoutException;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import io.lettuce.core.RedisException;
import java.time.Duration;
import java.util.List;
import kr.ac.kookmin.stream.common.BusinessException;
import kr.ac.kookmin.stream.common.CommonErrorCode;
import kr.ac.kookmin.stream.common.RateLimit;
import kr.ac.kookmin.stream.common.RateLimitResult;
import kr.ac.kookmin.stream.common.RateLimiter;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 키마다 Redis에 토큰 버킷을 둔다. 한도 여러 개는 한 버킷에 함께 걸려, 모두 남아 있어야 허용된다.
 */
@Component
@RequiredArgsConstructor
public class RedisRateLimiter implements RateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RedisRateLimiter.class);

    private final ProxyManager<String> proxyManager;

    /**
     * Redis에 닿지 못하면 {@link CommonErrorCode#SERVICE_UNAVAILABLE}을 던진다({@link RateLimiter} 계약).
     * Bucket4j는 Lettuce 명령이 실패하면 {@link RedisException}을, 호출 한 번의 상한을 넘으면 {@link TimeoutException}을 던진다.
     */
    @Override
    public RateLimitResult tryConsume(String key, List<RateLimit> limits) {
        try {
            return consume(key, limits);
        } catch (RedisException | TimeoutException e) {
            log.warn("Redis에 닿지 못해 요청 한도를 확인하지 못했습니다.", e);
            throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE);
        }
    }

    private RateLimitResult consume(String key, List<RateLimit> limits) {
        ConsumptionProbe probe = proxyManager.getProxy(key, () -> toBucketConfiguration(limits))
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
