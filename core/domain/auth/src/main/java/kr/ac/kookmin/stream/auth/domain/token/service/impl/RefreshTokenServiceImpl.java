package kr.ac.kookmin.stream.auth.domain.token.service.impl;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import kr.ac.kookmin.stream.auth.domain.token.domain.RefreshToken;
import kr.ac.kookmin.stream.auth.domain.token.domain.RefreshTokenErrorCode;
import kr.ac.kookmin.stream.auth.domain.token.domain.TokenClient;
import kr.ac.kookmin.stream.auth.domain.token.repository.RefreshTokenRepository;
import kr.ac.kookmin.stream.auth.domain.token.service.RefreshTokenService;
import kr.ac.kookmin.stream.common.BusinessException;
import kr.ac.kookmin.stream.common.HashUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
class RefreshTokenServiceImpl implements RefreshTokenService {

    // 원문이 충분히 무작위라 솔트 없는 SHA-256 해시로 저장해도 된다. 해시가 같아야 토큰으로 값을 찾을 수 있다
    private static final int TOKEN_BYTES = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final RefreshTokenRepository refreshTokenRepository;

    @Override
    public String issue(Long memberId, TokenClient client, LocalDateTime expiresAt) {
        String rawToken = generate();
        refreshTokenRepository.save(RefreshToken.of(memberId, client, HashUtil.hashSha256(rawToken), expiresAt));
        return rawToken;
    }

    @Override
    public RefreshToken consume(String rawToken) {
        return refreshTokenRepository.findAndDeleteByTokenHash(HashUtil.hashSha256(rawToken))
            .orElseThrow(() -> new BusinessException(RefreshTokenErrorCode.INVALID_REFRESH_TOKEN));
    }

    @Override
    public void revoke(String rawToken) {
        refreshTokenRepository.findAndDeleteByTokenHash(HashUtil.hashSha256(rawToken));
    }

    @Override
    public void revokeAll(Long memberId) {
        refreshTokenRepository.deleteAllByMemberId(memberId);
    }

    @Override
    public void revokeAllAdminLogins() {
        refreshTokenRepository.deleteAllAdminLogins();
    }

    private String generate() {
        byte[] bytes = new byte[TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
