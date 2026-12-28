package kr.ac.kookmin.stream.api.app.core.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import kr.ac.kookmin.stream.api.app.core.auth.request.LogoutRequest;
import kr.ac.kookmin.stream.api.app.core.auth.request.OAuthLoginRequest;
import kr.ac.kookmin.stream.api.app.core.auth.request.TokenRefreshRequest;
import kr.ac.kookmin.stream.api.app.core.auth.response.OAuthLoginResponse;
import kr.ac.kookmin.stream.api.app.core.auth.response.TokenRefreshResponse;
import kr.ac.kookmin.stream.api.common.dto.ApiResponse;
import kr.ac.kookmin.stream.api.common.openapi.ApiErrorCode;
import kr.ac.kookmin.stream.auth.domain.oauth.domain.OAuthErrorCode;
import kr.ac.kookmin.stream.auth.domain.token.domain.RefreshTokenErrorCode;
import kr.ac.kookmin.stream.common.CommonErrorCode;
import kr.ac.kookmin.stream.member.domain.member.domain.MemberErrorCode;

/**
 * 로그인 API의 문서 명세. 구현은 {@link AppAuthController}가 맡는다.
 * 학생 앱과 운영진 콘솔이 같이 쓰며, 접근 범위는 발급된 토큰의 role로 나뉜다.
 */
@Tag(name = "인증", description = "OAuth 로그인·토큰 재발급·로그아웃")
public interface AppAuthApi {

    /** provider 로그인. 앱·웹이 PKCE 로그인으로 받은 code를 서비스 토큰으로 바꾼다. */
    @Operation(summary = "OAuth 로그인",
        description = """
            provider(현재 kconnect)에서 받은 code·codeVerifier·redirectUri로 로그인한다.
            처음 로그인하면 회원이 만들어진다. signUpRequired가 true면 회원가입(전화번호·이메일·필수 약관 동의)이 필요하다.
            accessToken이 만료되면 refreshToken으로 POST /v1/auth/refresh를 불러 다시 받는다.""")
    @ApiErrorCode(type = CommonErrorCode.class, codes = {"INVALID_INPUT", "SERVICE_UNAVAILABLE"})
    @ApiErrorCode(type = OAuthErrorCode.class, codes = {
        "UNSUPPORTED_OAUTH_PROVIDER",
        "REDIRECT_URI_NOT_ALLOWED",
        "INVALID_AUTHORIZATION_CODE",
        "OAUTH_PROVIDER_UNAVAILABLE"
    })
    @ApiErrorCode(type = MemberErrorCode.class, codes = {"DEPARTMENT_NOT_ALLOWED"})
    ApiResponse<OAuthLoginResponse> login(String provider, OAuthLoginRequest request);

    /** 토큰 재발급. 학생 앱과 운영진 콘솔이 같이 쓴다. 인증 없이 호출한다. */
    @Operation(summary = "토큰 재발급",
        description = """
            리프레시 토큰으로 새 accessToken과 새 refreshToken을 받는다. 요청에 쓴 refreshToken은 지워지므로 응답의 값으로 바꿔 저장한다.
            role·학생회 부서는 회원 정보에서 다시 읽는다. 리프레시 토큰은 발급 후 기본 14일 동안 쓸 수 있다(JWT_REFRESH_TOKEN_EXPIRY).
            없거나 만료됐거나 이미 쓴 토큰, 탈퇴한 회원은 모두 INVALID_REFRESH_TOKEN이며 다시 로그인해야 한다.
            여러 요청이 동시에 401을 받아도 재발급은 한 번만 부른다. 같은 토큰으로 두 번 부르면 뒤의 요청은 실패한다.
            Authorization 헤더는 보지 않는다.""")
    @ApiErrorCode(type = CommonErrorCode.class, codes = {"INVALID_INPUT", "SERVICE_UNAVAILABLE"})
    @ApiErrorCode(type = RefreshTokenErrorCode.class, codes = {"INVALID_REFRESH_TOKEN"})
    ApiResponse<TokenRefreshResponse> refresh(TokenRefreshRequest request);

    /** 로그아웃. 학생 앱과 운영진 콘솔이 같이 쓴다. 인증 없이 호출한다. */
    @Operation(summary = "로그아웃",
        description = """
            이 기기의 refreshToken을 지운다. 다른 기기의 로그인은 그대로다.
            이미 지워졌거나 없는 토큰이어도 성공으로 응답한다. accessToken은 만료될 때까지 남으므로 클라이언트가 함께 버린다.
            Authorization 헤더는 보지 않는다.""")
    @ApiErrorCode(type = CommonErrorCode.class, codes = {"INVALID_INPUT", "SERVICE_UNAVAILABLE"})
    ApiResponse<Void> logout(LogoutRequest request);
}
