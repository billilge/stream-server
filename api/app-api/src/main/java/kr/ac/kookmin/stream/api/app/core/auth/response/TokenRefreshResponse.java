package kr.ac.kookmin.stream.api.app.core.auth.response;

import kr.ac.kookmin.stream.api.app.core.auth.usecase.AuthTokens;

/**
 * @param refreshToken 본문으로 보낸 요청(학생 앱·운영진 콘솔)에만 준다. 쿠키로 보냈으면 null이고 새 토큰은 쿠키로 간다
 */
public record TokenRefreshResponse(
    String accessToken,
    String refreshToken
) {
    public static TokenRefreshResponse from(AuthTokens tokens) {
        return new TokenRefreshResponse(tokens.accessToken(), tokens.refreshToken());
    }

    public static TokenRefreshResponse accessTokenOnly(AuthTokens tokens) {
        return new TokenRefreshResponse(tokens.accessToken(), null);
    }
}
