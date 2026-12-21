package kr.ac.kookmin.stream.auth.domain.token.domain;

import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * 로그인 한 번(기기 하나)에 발급한 리프레시 토큰. 원문은 클라이언트만 갖고, 서버는 해시만 저장한다.
 */
@Getter
@EqualsAndHashCode
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class RefreshToken {

    private Long id;
    private Long memberId;
    private TokenClient client;
    private String tokenHash;
    private LocalDateTime expiresAt;

    public static RefreshToken create(Long memberId, TokenClient client, String tokenHash, LocalDateTime expiresAt) {
        return new RefreshToken(null, memberId, client, tokenHash, expiresAt);
    }

    public static RefreshToken of(Long id, Long memberId, TokenClient client, String tokenHash, LocalDateTime expiresAt) {
        return new RefreshToken(id, memberId, client, tokenHash, expiresAt);
    }

    public boolean isExpired(LocalDateTime now) {
        return !now.isBefore(expiresAt);
    }
}
