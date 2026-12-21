package kr.ac.kookmin.stream.api.app.core.auth.response;

/**
 * @param refreshToken 새로 발급한 리프레시 토큰. 요청에 쓴 토큰은 지워졌으므로 이 값으로 바꿔 저장한다
 */
public record TokenRefreshResponse(
    String accessToken,
    String refreshToken
) {}
