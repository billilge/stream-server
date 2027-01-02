package kr.ac.kookmin.stream.auth.domain.token.service;

import java.time.LocalDateTime;
import kr.ac.kookmin.stream.auth.domain.token.domain.RefreshToken;
import kr.ac.kookmin.stream.auth.domain.token.domain.TokenClient;

public interface RefreshTokenService {

    /** 새 토큰의 원문을 돌려준다. 서버는 해시만 저장하므로 원문은 이때만 알 수 있다. */
    String issue(Long memberId, TokenClient client, LocalDateTime expiresAt);

    /**
     * 토큰을 한 번 쓰고 지운 뒤 지운 토큰을 돌려준다. 새 토큰은 호출하는 쪽이 같은 {@code client}로 {@link #issue}해 받는다.
     * 없거나 만료됐거나 이미 쓴 토큰이면 {@code INVALID_REFRESH_TOKEN}이다.
     */
    RefreshToken consume(String rawToken);

    /** 로그아웃. 없는 토큰이어도 그대로 끝난다. */
    void revoke(String rawToken);

    void revokeAll(Long memberId);

    /** 운영진 로그인(ADMIN)으로 받은 토큰을 모두 지운다. 공용 비밀번호를 바꿀 때 쓴다. */
    void revokeAllAdminLogins();
}
