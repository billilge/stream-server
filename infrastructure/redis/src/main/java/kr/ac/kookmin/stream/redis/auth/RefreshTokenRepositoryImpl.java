package kr.ac.kookmin.stream.redis.auth;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import kr.ac.kookmin.stream.auth.domain.token.domain.RefreshToken;
import kr.ac.kookmin.stream.auth.domain.token.domain.TokenClient;
import kr.ac.kookmin.stream.auth.domain.token.repository.RefreshTokenRepository;
import kr.ac.kookmin.stream.common.DateUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

/**
 * 토큰은 {@code refresh-token:{hash}}에 {@code memberId:client:만료시각(epoch ms)}로 두고 만료 시각에 TTL로 지운다.
 * <p>
 * 회원·client 단위로 지우려고 {@code refresh-token:member:{memberId}}, {@code refresh-token:client:{client}}에 해시 목록을 둔다.
 * 목록 항목에는 TTL이 없어, 점수를 만료 시각으로 둔 ZSET에 넣고 넣을 때마다 만료된 항목을 지운다.
 * 목록에 남은 지워진 토큰은 다음 정리 때까지 남을 뿐이고, 없는 키를 지우는 건 아무 일도 하지 않는다.
 */
@Repository
@RequiredArgsConstructor
public class RefreshTokenRepositoryImpl implements RefreshTokenRepository {

    private static final String TOKEN_KEY_PREFIX = "refresh-token:";
    private static final String MEMBER_KEY_PREFIX = "refresh-token:member:";
    private static final String CLIENT_KEY_PREFIX = "refresh-token:client:";
    private static final String DELIMITER = ":";

    private final StringRedisTemplate redisTemplate;

    // 토큰과 목록을 MULTI로 함께 쓴다. 목록에서 빠지면 탈퇴·비밀번호 변경 때 지울 수 없다
    @Override
    public void save(RefreshToken refreshToken) {
        long now = toEpochMilli(LocalDateTime.now(DateUtil.KST));
        long expiresAt = toEpochMilli(refreshToken.getExpiresAt());
        Duration ttl = Duration.ofMillis(expiresAt - now);
        String tokenHash = refreshToken.getTokenHash();
        String value = refreshToken.getMemberId() + DELIMITER + refreshToken.getClient().name() + DELIMITER + expiresAt;
        List<String> indexKeys = List.of(memberKey(refreshToken.getMemberId()), clientKey(refreshToken.getClient()));
        // 목록은 안에 든 토큰 중 가장 늦은 만료까지 남아야 한다. 만료 설정이 짧아져도 목록 TTL은 줄이지 않는다
        Map<String, Duration> indexTtls = indexKeys.stream()
            .collect(Collectors.toMap(key -> key, key -> longer(ttl, redisTemplate.getExpire(key, TimeUnit.MILLISECONDS))));

        redisTemplate.execute(new SessionCallback<List<Object>>() {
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
    }

    @Override
    public Optional<RefreshToken> findAndDeleteByTokenHash(String tokenHash) {
        String value = redisTemplate.opsForValue().getAndDelete(tokenKey(tokenHash));
        if (value == null) {
            return Optional.empty();
        }
        RefreshToken refreshToken = parse(tokenHash, value);
        redisTemplate.opsForZSet().remove(memberKey(refreshToken.getMemberId()), tokenHash);
        redisTemplate.opsForZSet().remove(clientKey(refreshToken.getClient()), tokenHash);
        return Optional.of(refreshToken);
    }

    @Override
    public void deleteAllByMemberId(Long memberId) {
        deleteAllIn(memberKey(memberId));
    }

    @Override
    public void deleteAllByClient(TokenClient client) {
        deleteAllIn(clientKey(client));
    }

    // 다른 목록에 남은 해시는 지운 토큰을 가리키게 되지만, 만료 시각에 정리된다
    private void deleteAllIn(String indexKey) {
        Set<String> tokenHashes = redisTemplate.opsForZSet().range(indexKey, 0, -1);
        if (tokenHashes != null && !tokenHashes.isEmpty()) {
            redisTemplate.delete(tokenHashes.stream().map(RefreshTokenRepositoryImpl::tokenKey).toList());
        }
        redisTemplate.delete(indexKey);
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
