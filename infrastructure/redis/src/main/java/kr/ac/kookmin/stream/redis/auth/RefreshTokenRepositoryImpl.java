package kr.ac.kookmin.stream.redis.auth;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import kr.ac.kookmin.stream.auth.domain.token.domain.RefreshToken;
import kr.ac.kookmin.stream.auth.domain.token.domain.TokenClient;
import kr.ac.kookmin.stream.auth.domain.token.repository.RefreshTokenRepository;
import kr.ac.kookmin.stream.redis.support.ExpiringIndex;
import kr.ac.kookmin.stream.redis.support.RedisExecutor;
import kr.ac.kookmin.stream.redis.support.RedisTimes;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

/**
 * 토큰은 {@code refresh-token:{hash}}에 {@code memberId:client:만료시각(epoch ms)}로 두고 만료 시각에 TTL로 지운다.
 * <p>
 * 회원 단위로 지우려고 {@code refresh-token:member:{memberId}}에, 공용 비밀번호 변경 때 지우려고 {@code refresh-token:client:ADMIN}에
 * 해시 목록({@link ExpiringIndex})을 둔다. APP 토큰은 client 단위로 지울 일이 없어 목록에 넣지 않는다.
 */
@Repository
@RequiredArgsConstructor
public class RefreshTokenRepositoryImpl implements RefreshTokenRepository {

    private static final String TOKEN_KEY_PREFIX = "refresh-token:";
    private static final String MEMBER_KEY_PREFIX = "refresh-token:member:";
    private static final String CLIENT_KEY_PREFIX = "refresh-token:client:";
    private static final String DELIMITER = ":";
    private static final TokenClient INDEXED_CLIENT = TokenClient.ADMIN;

    private final StringRedisTemplate redisTemplate;
    private final RedisExecutor redisExecutor;
    private final ExpiringIndex expiringIndex;

    // 토큰과 목록을 MULTI로 함께 쓴다. 목록에서 빠지면 탈퇴·비밀번호 변경 때 지울 수 없다
    @Override
    public void save(RefreshToken refreshToken) {
        long now = RedisTimes.nowEpochMilli();
        long expiresAt = RedisTimes.toEpochMilli(refreshToken.getExpiresAt());
        Duration ttl = Duration.ofMillis(expiresAt - now);
        String tokenHash = refreshToken.getTokenHash();
        String value = refreshToken.getMemberId() + DELIMITER + refreshToken.getClient().name() + DELIMITER + expiresAt;
        List<String> indexKeys = indexKeys(refreshToken.getMemberId(), refreshToken.getClient());

        redisExecutor.run(() -> {
            Map<String, Duration> indexTtls = indexKeys.stream()
                .collect(Collectors.toMap(key -> key, key -> expiringIndex.keyTtlAtLeast(key, ttl)));
            redisExecutor.inTransaction(ops -> {
                ops.opsForValue().set(tokenKey(tokenHash), value, ttl);
                indexKeys.forEach(key -> expiringIndex.add(ops, key, tokenHash, expiresAt, now, indexTtls.get(key)));
            });
        });
    }

    @Override
    public Optional<RefreshToken> findAndDeleteByTokenHash(String tokenHash) {
        return redisExecutor.execute(() -> {
            String value = redisTemplate.opsForValue().getAndDelete(tokenKey(tokenHash));
            if (value == null) {
                return Optional.empty();
            }
            RefreshToken refreshToken = parse(tokenHash, value);
            indexKeys(refreshToken.getMemberId(), refreshToken.getClient())
                .forEach(key -> expiringIndex.remove(key, tokenHash));
            return Optional.of(refreshToken);
        });
    }

    @Override
    public void deleteAllByMemberId(Long memberId) {
        redisExecutor.run(() -> deleteAllIn(memberKey(memberId)));
    }

    @Override
    public void deleteAllAdminLogins() {
        redisExecutor.run(() -> deleteAllIn(clientKey(INDEXED_CLIENT)));
    }

    // 다른 목록에 남은 해시는 만료 시각에 정리된다. 없는 키를 지우는 건 아무 일도 하지 않는다
    private void deleteAllIn(String indexKey) {
        Set<String> tokenHashes = expiringIndex.members(indexKey);
        if (!tokenHashes.isEmpty()) {
            redisTemplate.delete(tokenHashes.stream().map(RefreshTokenRepositoryImpl::tokenKey).toList());
        }
        expiringIndex.delete(indexKey);
    }

    private static List<String> indexKeys(Long memberId, TokenClient client) {
        List<String> keys = new ArrayList<>(List.of(memberKey(memberId)));
        if (client == INDEXED_CLIENT) {
            keys.add(clientKey(client));
        }
        return keys;
    }

    private static RefreshToken parse(String tokenHash, String value) {
        String[] parts = value.split(DELIMITER);
        return RefreshToken.of(Long.valueOf(parts[0]), TokenClient.valueOf(parts[1]), tokenHash,
            RedisTimes.fromEpochMilli(Long.parseLong(parts[2])));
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
