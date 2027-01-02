package kr.ac.kookmin.stream.api.app.core.auth;

import jakarta.servlet.http.HttpServletResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
 * 액세스 토큰은 응답 본문으로 주고 Authorization 헤더로 받는다. 리프레시 토큰은 학생 웹은 HttpOnly 쿠키로, 운영진 콘솔은 본문으로 주고받는다.
 */
@Tag(name = "인증", description = "OAuth 로그인·토큰 재발급·로그아웃")
public interface AppAuthApi {

    /** provider 로그인. 앱·웹이 PKCE 로그인으로 받은 code를 서비스 토큰으로 바꾼다. */
    @Operation(summary = "OAuth 로그인",
        description = """
            provider(현재 kconnect)에서 받은 code·codeVerifier·redirectUri로 로그인한다.
            처음 로그인하면 회원이 만들어진다. signUpRequired가 true면 회원가입(전화번호·이메일·필수 약관 동의)이 필요하다.
            accessToken은 본문으로 주고, API를 부를 때 Authorization: Bearer 헤더로 보낸다.
            리프레시 토큰은 HttpOnly 쿠키 refresh_token(Path=/v1/auth, 기본 14일)으로 주며 재발급·로그아웃에만 붙는다. 웹은 쿠키를 읽거나 저장하지 않는다.
            API가 401이면 POST /v1/auth/refresh를 부른다.""")
    @ApiErrorCode(type = CommonErrorCode.class, codes = {"INVALID_INPUT", "SERVICE_UNAVAILABLE"})
    @ApiErrorCode(type = OAuthErrorCode.class, codes = {
        "UNSUPPORTED_OAUTH_PROVIDER",
        "REDIRECT_URI_NOT_ALLOWED",
        "INVALID_AUTHORIZATION_CODE",
        "OAUTH_PROVIDER_UNAVAILABLE"
    })
    @ApiErrorCode(type = MemberErrorCode.class, codes = {"DEPARTMENT_NOT_ALLOWED"})
    ApiResponse<OAuthLoginResponse> login(String provider, OAuthLoginRequest request, HttpServletResponse httpResponse);

    /** 토큰 재발급. 인증 없이 호출한다. */
    @Operation(summary = "토큰 재발급",
        description = """
            리프레시 토큰으로 새 액세스 토큰과 새 리프레시 토큰을 받는다. 요청에 쓴 리프레시 토큰은 지워진다.
            - 학생 웹(브라우저): refresh_token 쿠키로 보내고(credentials) 본문은 비운다. 새 accessToken은 본문으로, 새 리프레시 토큰은 쿠키로 받는다(본문 refreshToken은 null)
            - 학생 앱·운영진 콘솔: 본문에 refreshToken을 넣는다. 새 두 토큰을 본문으로 받아 바꿔 저장한다
            본문에 refreshToken이 있으면 본문을 쓰고 쿠키는 보지 않는다.
            role·학생회 부서는 회원 정보에서 다시 읽는다. 리프레시 토큰은 발급 후 기본 14일 동안 쓸 수 있다(JWT_REFRESH_TOKEN_EXPIRY).
            없거나 만료됐거나 이미 쓴 토큰, 탈퇴한 회원은 모두 INVALID_REFRESH_TOKEN이며 다시 로그인해야 한다.
            같은 토큰으로 두 번 부르면 뒤의 요청은 실패한다. 웹뷰 여러 개가 동시에 실패하면, 진 쪽은 잠시 뒤 바뀐 쿠키로 한 번 더 부른다.
            실패해도 쿠키를 지우지 않는다(진 쪽이 이긴 쪽의 새 쿠키를 지우지 않게).
            Authorization 헤더는 보지 않는다.""")
    @ApiErrorCode(type = CommonErrorCode.class, codes = {"INVALID_INPUT", "SERVICE_UNAVAILABLE"})
    @ApiErrorCode(type = RefreshTokenErrorCode.class, codes = {"INVALID_REFRESH_TOKEN"})
    ApiResponse<TokenRefreshResponse> refresh(
        @Parameter(hidden = true) String cookieRefreshToken, TokenRefreshRequest request, HttpServletResponse httpResponse);

    /** 로그아웃. 인증 없이 호출한다. */
    @Operation(summary = "로그아웃",
        description = """
            이 기기의 리프레시 토큰을 지운다. 다른 기기의 로그인은 그대로다.
            리프레시 토큰은 refresh_token 쿠키(학생 웹) 또는 본문의 refreshToken(학생 앱·운영진 콘솔)으로 보낸다. 본문이 있으면 본문을 쓴다.
            refresh_token 쿠키를 지우는 응답을 준다. 이미 지워졌거나 없는 토큰이어도 성공으로 응답한다.
            액세스 토큰은 만료될 때까지 남으므로 클라이언트가 저장한 값을 함께 버린다.
            Authorization 헤더는 보지 않는다.""")
    @ApiErrorCode(type = CommonErrorCode.class, codes = {"INVALID_INPUT", "SERVICE_UNAVAILABLE"})
    ApiResponse<Void> logout(
        @Parameter(hidden = true) String cookieRefreshToken, LogoutRequest request, HttpServletResponse httpResponse);
}
