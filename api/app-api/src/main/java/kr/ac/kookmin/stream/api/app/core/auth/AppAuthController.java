package kr.ac.kookmin.stream.api.app.core.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Optional;
import kr.ac.kookmin.stream.api.app.core.auth.request.LogoutRequest;
import kr.ac.kookmin.stream.api.app.core.auth.request.OAuthLoginRequest;
import kr.ac.kookmin.stream.api.app.core.auth.request.TokenRefreshRequest;
import kr.ac.kookmin.stream.api.app.core.auth.response.OAuthLoginResponse;
import kr.ac.kookmin.stream.api.app.core.auth.response.TokenRefreshResponse;
import kr.ac.kookmin.stream.api.app.core.auth.usecase.OAuthLoginUseCase;
import kr.ac.kookmin.stream.api.app.core.auth.usecase.TokenRefreshUseCase;
import kr.ac.kookmin.stream.api.common.dto.ApiResponse;
import kr.ac.kookmin.stream.auth.domain.oauth.domain.OAuthProvider;
import kr.ac.kookmin.stream.auth.domain.token.domain.RefreshTokenErrorCode;
import kr.ac.kookmin.stream.auth.domain.token.service.RefreshTokenService;
import kr.ac.kookmin.stream.common.BusinessException;
import kr.ac.kookmin.stream.security.AuthCookies;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 학생 웹은 토큰을 쿠키로, 운영진 콘솔은 본문으로 주고받는다. 재발급·로그아웃은 리프레시 쿠키가 있으면 쿠키를, 없으면 본문을 쓴다.
 * <p>
 * 재발급이 401이어도 쿠키를 지우지 않는다. 여러 웹뷰가 같은 쿠키로 동시에 재발급하면 진 쪽의 401 응답이 이긴 쪽이 막 받은 새 쿠키까지 지운다.
 */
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
        OAuthLoginUseCase.Result result = oauthLoginUseCase.login(request.toCommand(OAuthProvider.from(provider)));
        authCookies.write(httpResponse, result.tokens());
        return ApiResponse.success(new OAuthLoginResponse(result.name(), result.signUpRequired()));
    }

    @Override
    @PostMapping("/refresh")
    public ApiResponse<TokenRefreshResponse> refresh(
        @RequestBody(required = false) TokenRefreshRequest request,
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {
        Optional<String> cookieToken = authCookies.refreshToken(httpRequest);
        if (cookieToken.isPresent()) {
            authCookies.write(httpResponse, tokenRefreshUseCase.refresh(cookieToken.get()));
            return ApiResponse.success();
        }
        String bodyToken = Optional.ofNullable(request).map(TokenRefreshRequest::refreshToken)
            .filter(token -> !token.isBlank())
            .orElseThrow(() -> new BusinessException(RefreshTokenErrorCode.INVALID_REFRESH_TOKEN));
        return ApiResponse.success(TokenRefreshResponse.from(tokenRefreshUseCase.refresh(bodyToken)));
    }

    @Override
    @PostMapping("/logout")
    public ApiResponse<Void> logout(
        @RequestBody(required = false) LogoutRequest request,
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {
        authCookies.refreshToken(httpRequest)
            .or(() -> Optional.ofNullable(request).map(LogoutRequest::refreshToken).filter(token -> !token.isBlank()))
            .ifPresent(refreshTokenService::revoke);
        authCookies.clear(httpResponse);
        return ApiResponse.success();
    }
}
