package kr.ac.kookmin.stream.redis.support;

import io.lettuce.core.RedisLoadingException;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import kr.ac.kookmin.stream.common.BusinessException;
import kr.ac.kookmin.stream.common.CommonErrorCode;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Valkey에 닿지 못하거나, 응답이 늦거나, 재시작 뒤 데이터를 읽는 중(LOADING)이면 503으로 바꾼다. 그 밖의 예외는 버그일 수 있어 그대로 둔다.
 */
@Component
@RequiredArgsConstructor
public class RedisExecutor {

    private static final Logger log = LoggerFactory.getLogger(RedisExecutor.class);

    private final StringRedisTemplate redisTemplate;

    public <T> T execute(Supplier<T> command) {
        try {
            return command.get();
        } catch (RedisConnectionFailureException | QueryTimeoutException e) {
            log.warn("Valkey에 닿지 못해 요청을 처리하지 못했습니다.", e);
            throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE);
        } catch (RedisSystemException e) {
            if (!(e.getCause() instanceof RedisLoadingException)) {
                throw e;
            }
            log.warn("Valkey가 데이터를 읽는 중이라 요청을 처리하지 못했습니다.", e);
            throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE);
        }
    }

    public void run(Runnable command) {
        execute(() -> {
            command.run();
            return null;
        });
    }

    // 안에서 보낸 명령의 결과는 exec 때 한꺼번에 나온다
    public List<Object> inTransaction(Consumer<RedisOperations<String, String>> commands) {
        return execute(() -> redisTemplate.execute(new SessionCallback<List<Object>>() {
            @Override
            @SuppressWarnings("unchecked")
            public <K, V> List<Object> execute(RedisOperations<K, V> operations) throws DataAccessException {
                RedisOperations<String, String> ops = (RedisOperations<String, String>) operations;
                ops.multi();
                commands.accept(ops);
                return ops.exec();
            }
        }));
    }
}
