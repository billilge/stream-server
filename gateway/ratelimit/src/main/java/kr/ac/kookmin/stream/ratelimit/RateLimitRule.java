package kr.ac.kookmin.stream.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import kr.ac.kookmin.stream.common.RateLimit;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.http.server.RequestPath;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

/**
 * {@link RateLimitProperties.Rule}의 경로를 기동 때 한 번만 해석해 둔 규칙.
 */
record RateLimitRule(
    String name,
    HttpMethod method,
    PathPattern pathPattern,
    RateLimitKeyType keyType,
    List<RateLimit> limits
) {

    static RateLimitRule of(String name, RateLimitProperties.Rule rule) {
        PathPattern pathPattern = PathPatternParser.defaultInstance.parse(rule.path());
        return new RateLimitRule(name, rule.method(), pathPattern, rule.key(), rule.limits());
    }

    // X-Forwarded-Prefix가 오면 getRequestURI()와 컨텍스트 경로 앞에 그 접두사가 붙는다.
    // 접두사를 뺀 애플리케이션 내부 경로로 비교해야 MVC가 핸들러를 찾는 경로와 같아져, 헤더로 규칙을 피할 수 없다
    boolean matches(HttpServletRequest request) {
        PathContainer path = RequestPath.parse(request.getRequestURI(), request.getContextPath()).pathWithinApplication();
        return method.matches(request.getMethod()) && pathPattern.matches(path);
    }
}
