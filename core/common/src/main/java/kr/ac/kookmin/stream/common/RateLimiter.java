package kr.ac.kookmin.stream.common;

import java.util.List;

/**
 * 키마다 요청 횟수를 세어 한도 안인지 판단한다. 구현은 {@code infrastructure:redis}가 맡는다.
 * <p>
 * 횟수를 세는 저장소에 닿지 못하면 허용하지 않고 {@link CommonErrorCode#SERVICE_UNAVAILABLE}로 {@link BusinessException}을 던진다.
 */
public interface RateLimiter {

    /** 모든 한도가 남아 있으면 한 번을 쓰고 허용한다. 하나라도 다 썼으면 쓰지 않고 거절한다. */
    RateLimitResult tryConsume(String key, List<RateLimit> limits);
}
