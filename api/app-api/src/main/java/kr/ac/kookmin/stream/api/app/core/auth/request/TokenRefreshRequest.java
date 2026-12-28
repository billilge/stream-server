package kr.ac.kookmin.stream.api.app.core.auth.request;

/**
 * 운영진 콘솔처럼 리프레시 토큰을 본문으로 보낼 때만 쓴다. 학생 웹은 리프레시 쿠키로 보내고 본문을 비운다.
 */
public record TokenRefreshRequest(
    String refreshToken
) {}
