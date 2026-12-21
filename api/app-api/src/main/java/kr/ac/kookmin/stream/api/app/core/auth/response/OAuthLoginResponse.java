package kr.ac.kookmin.stream.api.app.core.auth.response;

/**
 * @param refreshToken 액세스 토큰이 만료되면 새 토큰을 받을 때 쓴다. 로그인한 기기마다 따로 발급된다
 * @param signUpRequired 회원가입(전화번호·이메일·필수 약관 동의)을 마치지 않았으면 true. 앱은 이 값으로 회원가입 화면을 띄운다
 */
public record OAuthLoginResponse(
    String accessToken,
    String refreshToken,
    String name,
    boolean signUpRequired
) {}
