package kr.ac.kookmin.stream.common;

import java.time.Duration;

/**
 * {@code period}마다 {@code capacity}번까지 허용한다. 첫 요청부터 {@code period}가 지나면 한 번에 다시 채운다.
 */
public record RateLimit(long capacity, Duration period) {

    // 설정값으로 만들어지므로 잘못되면 기동 때 실패시킨다. 요청 때 Bucket4j가 거부하면 그 규칙에 걸린 요청이 모두 500이 된다
    public RateLimit {
        validateCapacity(capacity);
        validatePeriod(period);
    }

    private static void validateCapacity(long capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity는 1 이상이어야 합니다.");
        }
    }

    private static void validatePeriod(Duration period) {
        if (period == null || period.isZero() || period.isNegative()) {
            throw new IllegalArgumentException("period는 0보다 길어야 합니다.");
        }
    }
}
