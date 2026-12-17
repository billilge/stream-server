package kr.ac.kookmin.stream.security;

import java.util.Arrays;
import java.util.List;
import lombok.Getter;
import lombok.experimental.Accessors;
import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

/**
 * 인증 없이 여는 엔드포인트. SecurityConfig의 permitAll 대상이며 용도별로 묶어 관리한다.
 */
@Getter
@Accessors(fluent = true)
public enum PublicEndpoints {

    HEALTH_CHECK(List.of(
        "/actuator/health"
    )),
    SWAGGER(List.of(
        "/swagger-ui/**",
        "/swagger-ui.html",
        "/v3/api-docs/**"
    )),
    AUTH(List.of(
        "/v1/auth/login/*"
    )),
    // 액세스 토큰이 만료됐을 때도 부르므로 JwtAuthFilter가 Authorization 헤더를 보지 않는다
    TOKEN(List.of(
        "/v1/auth/refresh",
        "/v1/auth/logout"
    )),
    ADMIN_AUTH(List.of(
        "/v1/admin/auth/login"
    )),
    // 오프라인 디스플레이 기기는 로그인하지 않는다
    DISPLAY(List.of(
        "/v1/display"
    ));

    private static final List<PathPattern> ALL_PATH_PATTERNS = Arrays.stream(values())
        .flatMap(endpoints -> endpoints.pathPatterns.stream())
        .toList();

    private final List<String> patterns;
    private final List<PathPattern> pathPatterns;

    PublicEndpoints(List<String> patterns) {
        PathPatternParser parser = new PathPatternParser();
        this.patterns = patterns;
        this.pathPatterns = patterns.stream().map(parser::parse).toList();
    }

    public static String[] allPatterns() {
        return Arrays.stream(values())
            .flatMap(endpoints -> endpoints.patterns.stream())
            .toArray(String[]::new);
    }

    public boolean matches(String path) {
        PathContainer pathContainer = PathContainer.parsePath(path);
        return pathPatterns.stream().anyMatch(pathPattern -> pathPattern.matches(pathContainer));
    }

    public static boolean isPublic(String path) {
        PathContainer pathContainer = PathContainer.parsePath(path);
        return ALL_PATH_PATTERNS.stream()
            .anyMatch(pathPattern -> pathPattern.matches(pathContainer));
    }
}
