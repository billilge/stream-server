package kr.ac.kookmin.stream.redis.ratelimit;

import io.github.bucket4j.distributed.ExpirationAfterWriteStrategy;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import io.github.bucket4j.redis.lettuce.Bucket4jLettuce;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.codec.ByteArrayCodec;
import io.lettuce.core.codec.RedisCodec;
import io.lettuce.core.codec.StringCodec;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;

/**
 * 둘 다 {@code @Lazy}다. 기동 때 연결하면 Redis 없이는 앱이 뜨지 않는다. 첫 요청 때 연결하고, 실패하면 다음 요청 때 다시 만든다.
 */
@Configuration
public class RateLimitRedisConfig {

    /**
     * Bucket4j는 키를 문자열로, 버킷 상태를 바이트 배열로 읽고 쓴다. Boot가 만든 Lettuce 클라이언트에서 그 코덱으로 연결을 하나 더 연다.
     * 같은 클라이언트라 {@code spring.data.redis.timeout}이 이 연결의 명령에도 걸린다.
     */
    @Bean(destroyMethod = "close")
    @Lazy
    public StatefulRedisConnection<String, byte[]> rateLimitRedisConnection(LettuceConnectionFactory connectionFactory) {
        RedisClient redisClient = (RedisClient) connectionFactory.getRequiredNativeClient();
        return redisClient.connect(RedisCodec.of(StringCodec.UTF8, ByteArrayCodec.INSTANCE));
    }

    /**
     * 다 채워진 버킷은 처음 상태와 같으므로 Redis에 남겨 둘 필요가 없다. 그 시점에 TTL로 지운다.
     * <p>
     * Bucket4j 호출 한 번은 GET 다음에 EVAL을 보내고, CAS가 어긋나면 다시 보낸다. 명령 타임아웃은 명령마다 걸려 합이 그보다 길어질 수 있으므로,
     * 호출 한 번에도 같은 값({@code spring.data.redis.timeout})을 상한으로 건다. 넘으면 예외가 나 fail-open으로 허용된다.
     * 상한은 호출마다 따로 걸린다. 버킷이 없는 키(처음 오거나 다 차서 TTL로 지워진 키)는 없음을 확인하는 호출과 만드는 호출을 따로 하므로,
     * Redis가 느리게 응답하면 요청 하나가 최대 그 두 배까지 걸릴 수 있다. Redis가 아예 응답하지 않으면 첫 호출에서 끝난다.
     */
    @Bean
    @Lazy
    public ProxyManager<String> rateLimitProxyManager(
        StatefulRedisConnection<String, byte[]> rateLimitRedisConnection,
        LettuceConnectionFactory connectionFactory
    ) {
        return Bucket4jLettuce.casBasedBuilder(rateLimitRedisConnection)
            .expirationAfterWrite(ExpirationAfterWriteStrategy.basedOnTimeForRefillingBucketUpToMax(Duration.ZERO))
            .requestTimeout(connectionFactory.getClientConfiguration().getCommandTimeout())
            .build();
    }
}
