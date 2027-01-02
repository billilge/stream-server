package kr.ac.kookmin.stream.auth.domain.token.domain;

/**
 * 리프레시 토큰을 받은 로그인. 공용 비밀번호를 바꿀 때 운영진 로그인으로 받은 토큰만 골라 지운다.
 */
public enum TokenClient {
    APP,
    ADMIN
}
