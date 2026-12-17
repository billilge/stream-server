package kr.ac.kookmin.stream.auth.domain.token.service;

import java.time.LocalDateTime;

public interface RefreshTokenService {

    /** 리프레시 토큰을 새로 만들어 저장하고 원문을 돌려준다. 서버는 해시만 저장하므로 원문은 이때만 알 수 있다. */
    String issue(Long memberId, LocalDateTime expiresAt);

    /**
     * 토큰을 한 번 쓰고 지운 뒤 그 토큰의 회원 id를 돌려준다. 새 토큰은 호출하는 쪽이 {@link #issue}로 받는다.
     * 없거나 만료됐거나 이미 쓴 토큰이면 {@code INVALID_REFRESH_TOKEN}이다.
     */
    Long consume(String rawToken);

    /** 로그아웃. 없는 토큰이어도 그대로 끝난다. */
    void revoke(String rawToken);

    void revokeAll(Long memberId);
}
