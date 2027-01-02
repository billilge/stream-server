package kr.ac.kookmin.stream.redis.support;

import java.time.Instant;
import java.time.LocalDateTime;
import kr.ac.kookmin.stream.common.DateUtil;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * 도메인의 LocalDateTime(KST)과 Valkey에 저장하는 epoch ms를 오간다.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class RedisTimes {

    public static long toEpochMilli(LocalDateTime dateTime) {
        return dateTime.atZone(DateUtil.KST).toInstant().toEpochMilli();
    }

    public static LocalDateTime fromEpochMilli(long epochMilli) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMilli), DateUtil.KST);
    }

    public static long nowEpochMilli() {
        return toEpochMilli(LocalDateTime.now(DateUtil.KST));
    }
}
