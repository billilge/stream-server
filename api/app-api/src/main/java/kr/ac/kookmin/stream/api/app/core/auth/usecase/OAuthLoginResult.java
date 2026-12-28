package kr.ac.kookmin.stream.api.app.core.auth.usecase;

import kr.ac.kookmin.stream.security.AuthTokens;

// OAuthLoginUseCase가 조합한 결과. 리프레시 토큰은 쿠키로, 나머지는 응답 본문으로 나누는 일은 Controller가 한다.
public record OAuthLoginResult(AuthTokens tokens, String name, boolean signUpRequired) {
}
