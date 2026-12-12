package kr.ac.kookmin.stream.common;

import java.time.Duration;

/**
 * 거절됐으면 {@code retryAfter}가 지난 뒤 다시 시도할 수 있다. 허용됐으면 {@link Duration#ZERO}다.
 */
public record RateLimitResult(boolean allowed, Duration retryAfter) {

    public static RateLimitResult allow() {
        return new RateLimitResult(true, Duration.ZERO);
    }

    public static RateLimitResult reject(Duration retryAfter) {
        return new RateLimitResult(false, retryAfter);
    }
}
