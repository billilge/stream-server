package kr.ac.kookmin.stream.api.app.core.auth.response;

import kr.ac.kookmin.stream.security.AuthTokens;

/**
 * 리프레시 토큰을 본문으로 보낸 요청(운영진 콘솔)에만 준다. 쿠키로 보낸 요청은 새 쿠키를 받고 본문은 비어 있다.
 *
 * @param refreshToken 새로 발급한 리프레시 토큰. 요청에 쓴 토큰은 지워졌으므로 이 값으로 바꿔 저장한다
 */
public record TokenRefreshResponse(
    String accessToken,
    String refreshToken
) {
    public static TokenRefreshResponse from(AuthTokens tokens) {
        return new TokenRefreshResponse(tokens.accessToken(), tokens.refreshToken());
    }
}
