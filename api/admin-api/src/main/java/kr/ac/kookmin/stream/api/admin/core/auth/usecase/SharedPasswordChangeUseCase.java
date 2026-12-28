package kr.ac.kookmin.stream.api.admin.core.auth.usecase;

import kr.ac.kookmin.stream.auth.domain.admin.domain.AdminAuthConfigKeys;
import kr.ac.kookmin.stream.auth.domain.admin.domain.AdminAuthErrorCode;
import kr.ac.kookmin.stream.auth.domain.token.domain.TokenClient;
import kr.ac.kookmin.stream.auth.domain.token.service.RefreshTokenService;
import kr.ac.kookmin.stream.common.BusinessException;
import kr.ac.kookmin.stream.internal.domain.config.service.AdminConfigValueService;
import kr.ac.kookmin.stream.security.PasswordHasher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영진 공용 비밀번호를 바꾼다. 현재 비밀번호가 맞을 때만 새 비밀번호의 해시로 덮어쓴다.
 * 운영진 로그인으로 받은 리프레시 토큰은 모두 지운다. 비밀번호가 샌 경우 그 사이 받은 세션이 이어지지 않게 하려는 것이다.
 * 학생 앱 로그인 토큰과 이미 발급된 액세스 토큰(최대 1시간)은 그대로다.
 */
@Component
@RequiredArgsConstructor
public class SharedPasswordChangeUseCase {

    private final AdminConfigValueService adminConfigValueService;
    private final PasswordHasher passwordHasher;
    private final RefreshTokenService refreshTokenService;

    // 토큰은 Valkey라 트랜잭션 밖이지만 마지막에 지워, 실패하면 비밀번호 변경도 롤백된다
    @Transactional
    public void change(String currentPassword, String newPassword) {
        validateCurrentPassword(currentPassword);
        adminConfigValueService.upsertValue(AdminAuthConfigKeys.PASSWORD_HASH, passwordHasher.hash(newPassword));
        refreshTokenService.revokeAllByClient(TokenClient.ADMIN);
    }

    private void validateCurrentPassword(String currentPassword) {
        String passwordHash = adminConfigValueService.getValue(AdminAuthConfigKeys.PASSWORD_HASH)
            .orElseThrow(() -> new IllegalStateException("운영진 공용 비밀번호가 설정되지 않았습니다."));
        if (!passwordHasher.matches(currentPassword, passwordHash)) {
            throw new BusinessException(AdminAuthErrorCode.ADMIN_PASSWORD_MISMATCH);
        }
    }
}
