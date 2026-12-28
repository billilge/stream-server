package kr.ac.kookmin.stream.security;

import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import kr.ac.kookmin.stream.security.config.AuthCookieProperties;
import kr.ac.kookmin.stream.security.jwt.JwtProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * 학생 웹의 리프레시 토큰 쿠키. 재발급·로그아웃(/v1/auth)에만 붙고, 읽기는 컨트롤러의 {@code @CookieValue}가 한다.
 */
@Component
@RequiredArgsConstructor
public class AuthCookies {

    public static final String REFRESH_TOKEN = "refresh_token";

    private static final String REFRESH_TOKEN_PATH = "/v1/auth";

    private final AuthCookieProperties cookieProperties;
    private final JwtProperties jwtProperties;

    public void writeRefreshToken(HttpServletResponse response, String refreshToken) {
        addCookie(response, refreshToken, jwtProperties.refreshTokenExpiry());
    }

    public void clearRefreshToken(HttpServletResponse response) {
        addCookie(response, "", Duration.ZERO);
    }

    private void addCookie(HttpServletResponse response, String value, Duration maxAge) {
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(REFRESH_TOKEN, value)
            .httpOnly(true)
            .secure(cookieProperties.secure())
            .sameSite(cookieProperties.sameSite())
            .path(REFRESH_TOKEN_PATH)
            .maxAge(maxAge);
        String domain = cookieProperties.domain();
        if (domain != null && !domain.isBlank()) {
            builder.domain(domain);
        }
        response.addHeader(HttpHeaders.SET_COOKIE, builder.build().toString());
    }
}
