package kr.ac.kookmin.stream.redis.auth;

import io.lettuce.core.RedisLoadingException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import kr.ac.kookmin.stream.auth.domain.token.domain.RefreshToken;
import kr.ac.kookmin.stream.auth.domain.token.domain.TokenClient;
import kr.ac.kookmin.stream.auth.domain.token.repository.RefreshTokenRepository;
import kr.ac.kookmin.stream.common.BusinessException;
import kr.ac.kookmin.stream.common.CommonErrorCode;
import kr.ac.kookmin.stream.common.DateUtil;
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
import org.springframework.stereotype.Repository;

/**
 * 토큰은 {@code refresh-token:{hash}}에 {@code memberId:client:만료시각(epoch ms)}로 두고 만료 시각에 TTL로 지운다.
 * <p>
 * 회원 단위로 지우려고 {@code refresh-token:member:{memberId}}에, 공용 비밀번호 변경 때 지우려고 {@code refresh-token:client:ADMIN}에
 * 해시 목록을 둔다. APP 토큰은 client 단위로 지울 일이 없어 목록에 넣지 않는다.
 * 목록 항목에는 TTL이 없어, 점수를 만료 시각으로 둔 ZSET에 넣고 넣을 때마다 만료된 항목을 지운다.
 * <p>
 * Valkey에 닿지 못하거나, 응답이 늦거나, 재시작 뒤 데이터를 읽는 중일 때만 503이다. 그 밖의 예외는 버그일 수 있어 그대로 둔다.
 */
@Repository
@RequiredArgsConstructor
public class RefreshTokenRepositoryImpl implements RefreshTokenRepository {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenRepositoryImpl.class);

    private static final String TOKEN_KEY_PREFIX = "refresh-token:";
    private static final String MEMBER_KEY_PREFIX = "refresh-token:member:";
    private static final String CLIENT_KEY_PREFIX = "refresh-token:client:";
    private static final String DELIMITER = ":";
    private static final TokenClient INDEXED_CLIENT = TokenClient.ADMIN;

    private final StringRedisTemplate redisTemplate;

    // 토큰과 목록을 MULTI로 함께 쓴다. 목록에서 빠지면 탈퇴·비밀번호 변경 때 지울 수 없다
    @Override
    public void save(RefreshToken refreshToken) {
        long now = toEpochMilli(LocalDateTime.now(DateUtil.KST));
        long expiresAt = toEpochMilli(refreshToken.getExpiresAt());
        Duration ttl = Duration.ofMillis(expiresAt - now);
        String tokenHash = refreshToken.getTokenHash();
        String value = refreshToken.getMemberId() + DELIMITER + refreshToken.getClient().name() + DELIMITER + expiresAt;
        List<String> indexKeys = indexKeys(refreshToken.getMemberId(), refreshToken.getClient());

        execute(() -> {
            // 목록은 안에 든 토큰 중 가장 늦은 만료까지 남아야 한다. 만료 설정이 짧아져도 목록 TTL은 줄이지 않는다
            Map<String, Duration> indexTtls = indexKeys.stream()
                .collect(Collectors.toMap(key -> key, key -> longer(ttl, redisTemplate.getExpire(key, TimeUnit.MILLISECONDS))));
            return redisTemplate.execute(new SessionCallback<List<Object>>() {
                @Override
                @SuppressWarnings("unchecked")
                public <K, V> List<Object> execute(RedisOperations<K, V> operations) throws DataAccessException {
                    RedisOperations<String, String> ops = (RedisOperations<String, String>) operations;
                    ops.multi();
                    ops.opsForValue().set(tokenKey(tokenHash), value, ttl);
                    for (String indexKey : indexKeys) {
                        ops.opsForZSet().add(indexKey, tokenHash, expiresAt);
                        ops.opsForZSet().removeRangeByScore(indexKey, Double.NEGATIVE_INFINITY, now);
                        ops.expire(indexKey, indexTtls.get(indexKey));
                    }
                    return ops.exec();
                }
            });
        });
    }

    @Override
    public Optional<RefreshToken> findAndDeleteByTokenHash(String tokenHash) {
        return execute(() -> {
            String value = redisTemplate.opsForValue().getAndDelete(tokenKey(tokenHash));
            if (value == null) {
                return Optional.empty();
            }
            RefreshToken refreshToken = parse(tokenHash, value);
            for (String indexKey : indexKeys(refreshToken.getMemberId(), refreshToken.getClient())) {
                redisTemplate.opsForZSet().remove(indexKey, tokenHash);
            }
            return Optional.of(refreshToken);
        });
    }

    @Override
    public void deleteAllByMemberId(Long memberId) {
        execute(() -> deleteAllIn(memberKey(memberId)));
    }

    @Override
    public void deleteAllByClient(TokenClient client) {
        if (client != INDEXED_CLIENT) {
            throw new UnsupportedOperationException(client + " 토큰은 목록을 두지 않아 한꺼번에 지울 수 없습니다");
        }
        execute(() -> deleteAllIn(clientKey(client)));
    }

    // 다른 목록에 남은 해시는 만료 시각에 정리된다. 없는 키를 지우는 건 아무 일도 하지 않는다
    private boolean deleteAllIn(String indexKey) {
        Set<String> tokenHashes = redisTemplate.opsForZSet().range(indexKey, 0, -1);
        if (tokenHashes != null && !tokenHashes.isEmpty()) {
            redisTemplate.delete(tokenHashes.stream().map(RefreshTokenRepositoryImpl::tokenKey).toList());
        }
        return redisTemplate.delete(indexKey);
    }

    private <T> T execute(Supplier<T> command) {
        try {
            return command.get();
        } catch (RedisConnectionFailureException | QueryTimeoutException e) {
            log.warn("Valkey에 닿지 못해 리프레시 토큰을 처리하지 못했습니다.", e);
            throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE);
        } catch (RedisSystemException e) {
            // 재시작 뒤 AOF를 다시 읽는 동안 명령마다 LOADING으로 거절된다. 그 밖의 명령 오류는 버그일 수 있어 그대로 둔다
            if (!(e.getCause() instanceof RedisLoadingException)) {
                throw e;
            }
            log.warn("Valkey가 데이터를 읽는 중이라 리프레시 토큰을 처리하지 못했습니다.", e);
            throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE);
        }
    }

    private static List<String> indexKeys(Long memberId, TokenClient client) {
        List<String> keys = new ArrayList<>(List.of(memberKey(memberId)));
        if (client == INDEXED_CLIENT) {
            keys.add(clientKey(client));
        }
        return keys;
    }

    // getExpire는 키가 없으면 -2, TTL이 없으면 -1을 돌려준다
    private static Duration longer(Duration ttl, Long currentMillis) {
        if (currentMillis == null || currentMillis <= ttl.toMillis()) {
            return ttl;
        }
        return Duration.ofMillis(currentMillis);
    }

    private static RefreshToken parse(String tokenHash, String value) {
        String[] parts = value.split(DELIMITER);
        LocalDateTime expiresAt = LocalDateTime.ofInstant(Instant.ofEpochMilli(Long.parseLong(parts[2])), DateUtil.KST);
        return RefreshToken.of(Long.valueOf(parts[0]), TokenClient.valueOf(parts[1]), tokenHash, expiresAt);
    }

    private static long toEpochMilli(LocalDateTime dateTime) {
        return dateTime.atZone(DateUtil.KST).toInstant().toEpochMilli();
    }

    private static String tokenKey(String tokenHash) {
        return TOKEN_KEY_PREFIX + tokenHash;
    }

    private static String memberKey(Long memberId) {
        return MEMBER_KEY_PREFIX + memberId;
    }

    private static String clientKey(TokenClient client) {
        return CLIENT_KEY_PREFIX + client.name();
    }
}
