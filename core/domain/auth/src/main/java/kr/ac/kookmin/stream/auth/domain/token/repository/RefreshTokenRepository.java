package kr.ac.kookmin.stream.auth.domain.token.repository;

import java.time.LocalDateTime;
import java.util.Optional;
import kr.ac.kookmin.stream.auth.domain.token.domain.RefreshToken;
import kr.ac.kookmin.stream.auth.domain.token.domain.TokenClient;

public interface RefreshTokenRepository {
    Optional<RefreshToken> findByTokenHash(String tokenHash);
    RefreshToken save(RefreshToken refreshToken);
    /** 지운 행 수를 돌려준다. 같은 토큰으로 동시에 지우면 한쪽만 1을 받는다. */
    int deleteByTokenHash(String tokenHash);
    void deleteAllByMemberId(Long memberId);
    void deleteAllByClient(TokenClient client);
    int deleteAllByExpiresAtBefore(LocalDateTime before);
}
