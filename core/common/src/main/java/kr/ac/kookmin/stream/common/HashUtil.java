package kr.ac.kookmin.stream.common;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * 해시 계산 유틸.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class HashUtil {

    /** 솔트 없는 SHA-256 hex(소문자 64자). 같은 값이면 같은 해시가 나와 저장된 해시로 행을 찾거나 비교할 수 있다. */
    public static String hashSha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256을 지원하지 않는 JVM입니다", e);
        }
    }
}
