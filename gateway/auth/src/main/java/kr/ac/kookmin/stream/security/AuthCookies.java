package kr.ac.kookmin.stream.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import kr.ac.kookmin.stream.security.config.AuthCookieProperties;
import kr.ac.kookmin.stream.security.jwt.JwtProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * 학생 웹이 토큰을 HttpOnly 쿠키로 주고받는다. 스크립트가 토큰을 읽지 못하고, 앱의 웹뷰들이 쿠키 저장소를 같이 써서 같은 토큰을 쓴다.
 * <p>
 * 액세스 쿠키는 모든 API(/v1)에, 리프레시 쿠키는 재발급·로그아웃(/v1/auth)에만 붙는다. 쿠키 수명은 각 토큰의 만료와 같다.
 * 운영진 콘솔은 Authorization 헤더와 응답 본문을 그대로 쓴다.
 */
@Component
@RequiredArgsConstructor
public class AuthCookies {

    public static final String ACCESS_TOKEN = "access_token";
    public static final String REFRESH_TOKEN = "refresh_token";

    private static final String ACCESS_TOKEN_PATH = "/v1";
    private static final String REFRESH_TOKEN_PATH = "/v1/auth";

    private final AuthCookieProperties cookieProperties;
    private final JwtProperties jwtProperties;

    public void write(HttpServletResponse response, AuthTokens tokens) {
        addCookie(response, ACCESS_TOKEN, tokens.accessToken(), ACCESS_TOKEN_PATH,
            Duration.ofMillis(jwtProperties.accessTokenExpiry()));
        addCookie(response, REFRESH_TOKEN, tokens.refreshToken(), REFRESH_TOKEN_PATH, jwtProperties.refreshTokenExpiry());
    }

    public void clear(HttpServletResponse response) {
        addCookie(response, ACCESS_TOKEN, "", ACCESS_TOKEN_PATH, Duration.ZERO);
        addCookie(response, REFRESH_TOKEN, "", REFRESH_TOKEN_PATH, Duration.ZERO);
    }

    public Optional<String> refreshToken(HttpServletRequest request) {
        return read(request, REFRESH_TOKEN);
    }

    public static Optional<String> read(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        return Arrays.stream(cookies)
            .filter(cookie -> name.equals(cookie.getName()))
            .map(Cookie::getValue)
            .filter(value -> !value.isBlank())
            .findFirst();
    }

    private void addCookie(HttpServletResponse response, String name, String value, String path, Duration maxAge) {
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(name, value)
            .httpOnly(true)
            .secure(cookieProperties.secure())
            .sameSite(cookieProperties.sameSite())
            .path(path)
            .maxAge(maxAge);
        String domain = cookieProperties.domain();
        if (domain != null && !domain.isBlank()) {
            builder.domain(domain);
        }
        response.addHeader(HttpHeaders.SET_COOKIE, builder.build().toString());
    }
}
