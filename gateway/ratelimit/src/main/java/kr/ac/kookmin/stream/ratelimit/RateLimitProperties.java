package kr.ac.kookmin.stream.ratelimit;

import java.util.List;
import java.util.Map;
import kr.ac.kookmin.stream.common.RateLimit;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.http.HttpMethod;

/**
 * 경로별 요청 한도. 요청 하나는 위에서부터 처음 맞는 규칙 하나로만 센다.
 *
 * @param enabled false면 필터가 아무것도 하지 않고 Redis에도 연결하지 않는다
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
    ) {}
}
