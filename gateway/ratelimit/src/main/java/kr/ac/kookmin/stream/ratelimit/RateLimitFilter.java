package kr.ac.kookmin.stream.ratelimit;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import kr.ac.kookmin.stream.common.BusinessException;
import kr.ac.kookmin.stream.common.CommonErrorCode;
import kr.ac.kookmin.stream.common.PrincipalProvider;
import kr.ac.kookmin.stream.common.RateLimitResult;
import kr.ac.kookmin.stream.common.RateLimiter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * yml 규칙에 맞는 요청의 횟수를 세어 한도를 넘으면 429로 막는다.
 * <p>
 * Security 체인(-100)과 {@code MdcUserIdFilter}(-80) 뒤에 둔다. 인증이 끝나야 회원 id를 알 수 있고, 인증에 실패한 요청은 세지 않는다.
 * 429와, Redis에 닿지 못해 한도를 확인하지 못했을 때의 503은 {@code RestAuthenticationEntryPoint}처럼 {@link HandlerExceptionResolver}에 넘겨
 * 다른 에러와 같은 {@code ApiResponse}로 내보낸다. 한도를 확인하지 못한 요청은 컨트롤러로 넘기지 않는다.
 */
@Component
@Order(-70)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final String KEY_PREFIX = "rate-limit:";

    private final boolean enabled;
    private final List<RateLimitRule> rules;
    private final RateLimiter rateLimiter;
    private final PrincipalProvider principalProvider;
    private final HandlerExceptionResolver handlerExceptionResolver;

    // 경로 패턴을 요청마다 해석하지 않도록 기동 때 규칙으로 바꿔 둔다
    public RateLimitFilter(
        RateLimitProperties properties,
        RateLimiter rateLimiter,
        PrincipalProvider principalProvider,
        @Qualifier("handlerExceptionResolver") HandlerExceptionResolver handlerExceptionResolver
    ) {
        this.enabled = properties.enabled();
        this.rules = properties.rules().entrySet().stream()
            .map(entry -> RateLimitRule.of(entry.getKey(), entry.getValue()))
            .toList();
        this.rateLimiter = rateLimiter;
        this.principalProvider = principalProvider;
        this.handlerExceptionResolver = handlerExceptionResolver;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !enabled;
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        Optional<RateLimitRule> rule = findRule(request);
        if (rule.isPresent()) {
            try {
                RateLimitResult result = consume(rule.get(), request);
                if (!result.allowed()) {
                    reject(request, response, result.retryAfter());
                    return;
                }
            } catch (BusinessException e) {
                handlerExceptionResolver.resolveException(request, response, null, e);
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private Optional<RateLimitRule> findRule(HttpServletRequest request) {
        return rules.stream()
            .filter(rule -> rule.matches(request))
            .findFirst();
    }

    private RateLimitResult consume(RateLimitRule rule, HttpServletRequest request) {
        return resolveKeyValue(rule.keyType(), request)
            .map(value -> rateLimiter.tryConsume(KEY_PREFIX + rule.name() + ":" + value, rule.limits()))
            .orElseGet(RateLimitResult::allow);
    }

    // 프록시 뒤에서도 실제 IP가 오도록 common-api가 forward-headers-strategy=framework를 켜 둔다
    private Optional<String> resolveKeyValue(RateLimitKeyType keyType, HttpServletRequest request) {
        return switch (keyType) {
            case MEMBER -> findMemberId();
            case IP -> Optional.of(request.getRemoteAddr());
        };
    }

    // 회원 id를 모르면 세지 않는다. 인증이 필요한 경로라면 Security가 이미 401로 막았다
    private Optional<String> findMemberId() {
        try {
            return Optional.of(String.valueOf(principalProvider.userId()));
        } catch (BusinessException e) {
            return Optional.empty();
        }
    }

    private void reject(HttpServletRequest request, HttpServletResponse response, Duration retryAfter) {
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(toRetryAfterSeconds(retryAfter)));
        handlerExceptionResolver.resolveException(
            request, response, null, new BusinessException(CommonErrorCode.RATE_LIMIT_EXCEEDED));
    }

    // Retry-After는 초 단위 정수다. 내림하면 그 시각에 다시 보내도 또 거절되므로 올리고, 최소 1초로 둔다
    private static long toRetryAfterSeconds(Duration retryAfter) {
        long seconds = (retryAfter.toMillis() + 999) / 1000;
        return Math.max(1, seconds);
    }
}
