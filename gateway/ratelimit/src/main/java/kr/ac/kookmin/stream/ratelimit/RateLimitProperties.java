package kr.ac.kookmin.stream.ratelimit;

import java.util.List;
import java.util.Map;
import kr.ac.kookmin.stream.common.RateLimit;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.http.HttpMethod;

/**
 * 경로별 요청 한도. 요청 하나는 위에서부터 처음 맞는 규칙 하나로만 센다.
 *
 * @param enabled false면 필터가 요청 횟수를 세지 않는다. Redis에는 그대로 연결한다
 * @param rules   규칙 이름과 규칙. 이름은 Redis 키에 들어간다
 */
@ConfigurationProperties(prefix = "rate-limit")
public record RateLimitProperties(
    boolean enabled,
    Map<String, Rule> rules
) {

    /**
     * @param path   {@code PathPattern} 문법 (예: {@code /v1/auth/login/*})
     * @param limits 모두 남아 있어야 허용한다
     */
    public record Rule(
        HttpMethod method,
        String path,
        RateLimitKeyType key,
        List<RateLimit> limits
    ) {

        // 값이 빠지면 요청 때 NPE로 500이 나거나, fail-open에 묻혀 규칙이 조용히 꺼진다. 그래서 기동 때 실패시킨다
        public Rule {
            validateRequired(method, "method");
            validateRequired(key, "key");
            validatePath(path);
            validateLimits(limits);
        }

        private static void validateRequired(Object value, String name) {
            if (value == null) {
                throw new IllegalArgumentException(name + " 값을 지정해야 합니다.");
            }
        }

        private static void validatePath(String path) {
            if (path == null || path.isBlank()) {
                throw new IllegalArgumentException("path 값을 지정해야 합니다.");
            }
        }

        private static void validateLimits(List<RateLimit> limits) {
            if (limits == null || limits.isEmpty()) {
                throw new IllegalArgumentException("limits에 한도를 하나 이상 지정해야 합니다.");
            }
        }
    }
}
