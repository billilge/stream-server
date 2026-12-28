package kr.ac.kookmin.stream.auth.domain.token.repository;

import java.util.Optional;
import kr.ac.kookmin.stream.auth.domain.token.domain.RefreshToken;
import kr.ac.kookmin.stream.auth.domain.token.domain.TokenClient;

/** 만료 시각이 지난 토큰은 저장소가 스스로 지운다. */
public interface RefreshTokenRepository {
    void save(RefreshToken refreshToken);
    /** 꺼내면서 지운다. 같은 토큰으로 동시에 부르면 한쪽만 값을 받는다. 없거나 만료됐으면 빈 값이다. */
    Optional<RefreshToken> findAndDeleteByTokenHash(String tokenHash);
    void deleteAllByMemberId(Long memberId);
    /** 공용 비밀번호 변경용이라 ADMIN만 지원한다. */
    void deleteAllByClient(TokenClient client);
}
