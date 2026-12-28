package kr.ac.kookmin.stream.api.app.core.auth;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Optional;
import kr.ac.kookmin.stream.api.app.core.auth.request.LogoutRequest;
import kr.ac.kookmin.stream.api.app.core.auth.request.OAuthLoginRequest;
import kr.ac.kookmin.stream.api.app.core.auth.request.TokenRefreshRequest;
import kr.ac.kookmin.stream.api.app.core.auth.response.OAuthLoginResponse;
import kr.ac.kookmin.stream.api.app.core.auth.response.TokenRefreshResponse;
import kr.ac.kookmin.stream.api.app.core.auth.usecase.OAuthLoginResult;
import kr.ac.kookmin.stream.api.app.core.auth.usecase.OAuthLoginUseCase;
import kr.ac.kookmin.stream.api.app.core.auth.usecase.TokenRefreshUseCase;
import kr.ac.kookmin.stream.api.common.dto.ApiResponse;
import kr.ac.kookmin.stream.auth.domain.oauth.domain.OAuthProvider;
import kr.ac.kookmin.stream.auth.domain.token.domain.RefreshTokenErrorCode;
import kr.ac.kookmin.stream.auth.domain.token.service.RefreshTokenService;
import kr.ac.kookmin.stream.common.BusinessException;
import kr.ac.kookmin.stream.security.AuthCookies;
import kr.ac.kookmin.stream.security.AuthTokens;
import lombok.RequiredArgsConstructor;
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

    private final OAuthLoginUseCase oauthLoginUseCase;
    private final TokenRefreshUseCase tokenRefreshUseCase;
    private final RefreshTokenService refreshTokenService;
    private final AuthCookies authCookies;

    @Override
    @PostMapping("/login/{provider}")
    public ApiResponse<OAuthLoginResponse> login(
        @PathVariable String provider,
        @Valid @RequestBody OAuthLoginRequest request,
        HttpServletResponse httpResponse
    ) {
        OAuthLoginResult result = oauthLoginUseCase.login(request.toCommand(OAuthProvider.from(provider)));
        authCookies.writeRefreshToken(httpResponse, result.tokens().refreshToken());
        return ApiResponse.success(new OAuthLoginResponse(result.tokens().accessToken(), result.name(), result.signUpRequired()));
    }

    // 실패해도 쿠키를 지우지 않는다. 동시 재발급에서 진 쪽이 이긴 쪽의 새 쿠키까지 지우게 된다
    @Override
    @PostMapping("/refresh")
    public ApiResponse<TokenRefreshResponse> refresh(
        @CookieValue(name = AuthCookies.REFRESH_TOKEN, required = false) String cookieRefreshToken,
        @RequestBody(required = false) TokenRefreshRequest request,
        HttpServletResponse httpResponse
    ) {
        if (hasText(cookieRefreshToken)) {
            AuthTokens tokens = tokenRefreshUseCase.refresh(cookieRefreshToken);
            authCookies.writeRefreshToken(httpResponse, tokens.refreshToken());
            return ApiResponse.success(TokenRefreshResponse.accessTokenOnly(tokens));
        }
        String bodyToken = Optional.ofNullable(request).map(TokenRefreshRequest::refreshToken)
            .filter(AppAuthController::hasText)
            .orElseThrow(() -> new BusinessException(RefreshTokenErrorCode.INVALID_REFRESH_TOKEN));
        return ApiResponse.success(TokenRefreshResponse.from(tokenRefreshUseCase.refresh(bodyToken)));
    }

    @Override
    @PostMapping("/logout")
    public ApiResponse<Void> logout(
        @CookieValue(name = AuthCookies.REFRESH_TOKEN, required = false) String cookieRefreshToken,
        @RequestBody(required = false) LogoutRequest request,
        HttpServletResponse httpResponse
    ) {
        Optional.ofNullable(cookieRefreshToken).filter(AppAuthController::hasText)
            .or(() -> Optional.ofNullable(request).map(LogoutRequest::refreshToken).filter(AppAuthController::hasText))
            .ifPresent(refreshTokenService::revoke);
        authCookies.clearRefreshToken(httpResponse);
        return ApiResponse.success();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
