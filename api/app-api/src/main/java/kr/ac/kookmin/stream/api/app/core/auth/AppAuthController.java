package kr.ac.kookmin.stream.api.app.core.auth;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Optional;
import kr.ac.kookmin.stream.api.app.core.auth.request.LogoutRequest;
import kr.ac.kookmin.stream.api.app.core.auth.request.OAuthLoginRequest;
import kr.ac.kookmin.stream.api.app.core.auth.request.TokenRefreshRequest;
import kr.ac.kookmin.stream.api.app.core.auth.response.OAuthLoginResponse;
import kr.ac.kookmin.stream.api.app.core.auth.response.TokenRefreshResponse;
import kr.ac.kookmin.stream.api.app.core.auth.usecase.AuthTokens;
import kr.ac.kookmin.stream.api.app.core.auth.usecase.OAuthLoginResult;
import kr.ac.kookmin.stream.api.app.core.auth.usecase.OAuthLoginUseCase;
import kr.ac.kookmin.stream.api.app.core.auth.usecase.TokenRefreshUseCase;
import kr.ac.kookmin.stream.api.common.cookie.CookieWriter;
import kr.ac.kookmin.stream.api.common.dto.ApiResponse;
import kr.ac.kookmin.stream.auth.domain.oauth.domain.OAuthProvider;
import kr.ac.kookmin.stream.auth.domain.token.domain.RefreshTokenErrorCode;
import kr.ac.kookmin.stream.auth.domain.token.service.RefreshTokenService;
import kr.ac.kookmin.stream.common.BusinessException;
import kr.ac.kookmin.stream.security.AuthTokenIssuer;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/auth")
@RequiredArgsConstructor
public class AppAuthController implements AppAuthApi {

    // 재발급·로그아웃에만 붙는다
    private static final String REFRESH_TOKEN_COOKIE = "refresh_token";
    private static final String REFRESH_TOKEN_COOKIE_PATH = "/v1/auth";

    private final OAuthLoginUseCase oauthLoginUseCase;
    private final TokenRefreshUseCase tokenRefreshUseCase;
    private final RefreshTokenService refreshTokenService;
    private final AuthTokenIssuer authTokenIssuer;
    private final CookieWriter cookieWriter;

    @Override
    @PostMapping("/login/{provider}")
    public ApiResponse<OAuthLoginResponse> login(
        @PathVariable String provider,
        @Valid @RequestBody OAuthLoginRequest request,
        HttpServletResponse httpResponse
    ) {
        OAuthLoginResult result = oauthLoginUseCase.login(request.toCommand(OAuthProvider.from(provider)));
        writeRefreshTokenCookie(httpResponse, result.tokens().refreshToken());
        return ApiResponse.success(new OAuthLoginResponse(result.tokens().accessToken(), result.name(), result.signUpRequired()));
    }

    // 본문을 먼저 본다. 앱은 웹뷰 쿠키를 보안 저장소로 옮긴 뒤 본문으로 부르는데, Android는 앱 요청에도 웹뷰 쿠키가 실린다.
    // 실패해도 쿠키를 지우지 않는다. 동시 재발급에서 진 쪽이 이긴 쪽의 새 쿠키까지 지우게 된다
    @Override
    @PostMapping("/refresh")
    public ApiResponse<TokenRefreshResponse> refresh(
        @CookieValue(name = REFRESH_TOKEN_COOKIE, required = false) String cookieRefreshToken,
        @RequestBody(required = false) TokenRefreshRequest request,
        HttpServletResponse httpResponse
    ) {
        Optional<String> bodyToken = Optional.ofNullable(request).map(TokenRefreshRequest::refreshToken)
            .filter(StringUtils::hasText);
        if (bodyToken.isPresent()) {
            return ApiResponse.success(TokenRefreshResponse.from(tokenRefreshUseCase.refresh(bodyToken.get())));
        }
        if (!StringUtils.hasText(cookieRefreshToken)) {
            throw new BusinessException(RefreshTokenErrorCode.INVALID_REFRESH_TOKEN);
        }
        AuthTokens tokens = tokenRefreshUseCase.refresh(cookieRefreshToken);
        writeRefreshTokenCookie(httpResponse, tokens.refreshToken());
        return ApiResponse.success(TokenRefreshResponse.accessTokenOnly(tokens));
    }

    @Override
    @PostMapping("/logout")
    public ApiResponse<Void> logout(
        @CookieValue(name = REFRESH_TOKEN_COOKIE, required = false) String cookieRefreshToken,
        @RequestBody(required = false) LogoutRequest request,
        HttpServletResponse httpResponse
    ) {
        Optional.ofNullable(request).map(LogoutRequest::refreshToken).filter(StringUtils::hasText)
            .or(() -> Optional.ofNullable(cookieRefreshToken).filter(StringUtils::hasText))
            .ifPresent(refreshTokenService::revoke);
        cookieWriter.delete(httpResponse, REFRESH_TOKEN_COOKIE, REFRESH_TOKEN_COOKIE_PATH);
        return ApiResponse.success();
    }

    private void writeRefreshTokenCookie(HttpServletResponse httpResponse, String refreshToken) {
        cookieWriter.write(httpResponse, REFRESH_TOKEN_COOKIE, refreshToken, REFRESH_TOKEN_COOKIE_PATH,
            authTokenIssuer.refreshTokenExpiry());
    }
}
