package kr.ac.kookmin.stream.auth.domain.token.domain;

import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * 로그인 한 번(기기 하나)에 발급한 리프레시 토큰. 원문은 클라이언트만 갖고, 서버는 해시만 저장한다.
 * 만료된 토큰은 저장소에서 사라지므로 따로 만료를 확인하지 않는다.
 */
@Getter
@EqualsAndHashCode
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class RefreshToken {

    private Long memberId;
    private TokenClient client;
    private String tokenHash;
    private LocalDateTime expiresAt;

    public static RefreshToken of(Long memberId, TokenClient client, String tokenHash, LocalDateTime expiresAt) {
        return new RefreshToken(memberId, client, tokenHash, expiresAt);
    }
}
