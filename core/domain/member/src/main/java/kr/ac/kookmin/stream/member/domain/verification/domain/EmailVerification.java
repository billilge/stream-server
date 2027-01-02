package kr.ac.kookmin.stream.member.domain.verification.domain;

import java.time.Duration;
import java.time.LocalDateTime;
import kr.ac.kookmin.stream.common.HashUtil;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * 이메일 인증 코드 발송 기록. 코드는 원문 없이 SHA-256 해시로만 저장한다.
 */
@Getter
@EqualsAndHashCode
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class EmailVerification {

    public static final Duration CODE_VALIDITY = Duration.ofMinutes(5);
    public static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final Duration SIGN_UP_VALIDITY = Duration.ofMinutes(30);

    private Long id;
    private Long memberId;
    private String email;
    private String codeHash;
    private LocalDateTime sentAt;
    private int failedAttempts;
    private LocalDateTime verifiedAt;

    public static EmailVerification create(Long memberId, String email, String code, LocalDateTime now) {
        return new EmailVerification(null, memberId, email, HashUtil.hashSha256(code), now, 0, null);
    }

    public static EmailVerification of(
        Long id,
        Long memberId,
        String email,
        String codeHash,
        LocalDateTime sentAt,
        int failedAttempts,
        LocalDateTime verifiedAt
    ) {
        return new EmailVerification(id, memberId, email, codeHash, sentAt, failedAttempts, verifiedAt);
    }

    public boolean isFor(String email) {
        return this.email.equals(email);
    }

    public boolean isVerified() {
        return verifiedAt != null;
    }

    public boolean isExpired(LocalDateTime now) {
        return !now.isBefore(sentAt.plus(CODE_VALIDITY));
    }

    public boolean isInResendCooldown(LocalDateTime now) {
        return now.isBefore(sentAt.plus(RESEND_COOLDOWN));
    }

    public boolean hasExceededFailedAttempts() {
        return failedAttempts >= MAX_FAILED_ATTEMPTS;
    }

    public boolean matchesCode(String code) {
        return codeHash.equals(HashUtil.hashSha256(code));
    }

    public void recordFailedAttempt() {
        failedAttempts++;
    }

    public void verify(LocalDateTime now) {
        verifiedAt = now;
    }

    public boolean canSignUpWith(String email, LocalDateTime now) {
        return isFor(email) && isVerified() && now.isBefore(verifiedAt.plus(SIGN_UP_VALIDITY));
    }
}
