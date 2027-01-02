package kr.ac.kookmin.stream.api.common.cookie;

import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import kr.ac.kookmin.stream.security.AuthCookieProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * 응답에 HttpOnly 쿠키를 싣는다. Secure·SameSite·Domain은 환경마다 달라 설정(auth.cookie.*)을 따르고,
 * 이름·경로·수명은 쿠키를 쓰는 쪽이 정한다.
 */
@Component
@RequiredArgsConstructor
public class CookieWriter {

    private final AuthCookieProperties cookieProperties;

    public void write(HttpServletResponse response, String name, String value, String path, Duration maxAge) {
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

    public void delete(HttpServletResponse response, String name, String path) {
        write(response, name, "", path, Duration.ZERO);
    }
}
