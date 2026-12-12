package kr.ac.kookmin.stream.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import kr.ac.kookmin.stream.common.RateLimit;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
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

    boolean matches(HttpServletRequest request) {
        return method.matches(request.getMethod())
            && pathPattern.matches(PathContainer.parsePath(request.getRequestURI()));
    }
}
