package kr.ac.kookmin.stream.auth.domain.token.service.impl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import kr.ac.kookmin.stream.auth.domain.token.domain.RefreshToken;
import kr.ac.kookmin.stream.auth.domain.token.domain.RefreshTokenErrorCode;
import kr.ac.kookmin.stream.auth.domain.token.domain.TokenClient;
import kr.ac.kookmin.stream.auth.domain.token.repository.RefreshTokenRepository;
import kr.ac.kookmin.stream.auth.domain.token.service.RefreshTokenService;
import kr.ac.kookmin.stream.common.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
class RefreshTokenServiceImpl implements RefreshTokenService {

    private static final int TOKEN_BYTES = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final RefreshTokenRepository refreshTokenRepository;

    @Override
    public String issue(Long memberId, TokenClient client, LocalDateTime expiresAt) {
        String rawToken = generate();
        refreshTokenRepository.save(RefreshToken.of(memberId, client, hash(rawToken), expiresAt));
        return rawToken;
    }

    @Override
    public RefreshToken consume(String rawToken) {
        return refreshTokenRepository.findAndDeleteByTokenHash(hash(rawToken))
            .orElseThrow(() -> new BusinessException(RefreshTokenErrorCode.INVALID_REFRESH_TOKEN));
    }

    @Override
    public void revoke(String rawToken) {
        refreshTokenRepository.findAndDeleteByTokenHash(hash(rawToken));
    }

    @Override
    public void revokeAll(Long memberId) {
        refreshTokenRepository.deleteAllByMemberId(memberId);
    }

    @Override
    public void revokeAllByClient(TokenClient client) {
        refreshTokenRepository.deleteAllByClient(client);
    }

    private String generate() {
        byte[] bytes = new byte[TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    // 원문이 충분히 무작위라 솔트 없는 SHA-256으로 충분하다. 해시가 같아야 토큰으로 행을 찾을 수 있다
    private String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
