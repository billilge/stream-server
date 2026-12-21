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
import kr.ac.kookmin.stream.common.DateUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
class RefreshTokenServiceImpl implements RefreshTokenService {

    private static final int TOKEN_BYTES = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final RefreshTokenRepository refreshTokenRepository;

    @Override
    @Transactional
    public String issue(Long memberId, TokenClient client, LocalDateTime expiresAt) {
        String rawToken = generate();
        refreshTokenRepository.save(RefreshToken.create(memberId, client, hash(rawToken), expiresAt));
        return rawToken;
    }

    // 같은 토큰으로 동시에 오면 DELETE가 행 잠금으로 줄을 서고, 뒤에 온 쪽은 0건을 지워 거부된다
    @Override
    @Transactional
    public RefreshToken consume(String rawToken) {
        String tokenHash = hash(rawToken);
        RefreshToken refreshToken = refreshTokenRepository.findByTokenHash(tokenHash)
            .orElseThrow(() -> new BusinessException(RefreshTokenErrorCode.INVALID_REFRESH_TOKEN));
        if (refreshToken.isExpired(LocalDateTime.now(DateUtil.KST))) {
            throw new BusinessException(RefreshTokenErrorCode.INVALID_REFRESH_TOKEN);
        }
        if (refreshTokenRepository.deleteByTokenHash(tokenHash) == 0) {
            throw new BusinessException(RefreshTokenErrorCode.INVALID_REFRESH_TOKEN);
        }
        return refreshToken;
    }

    @Override
    @Transactional
    public void revoke(String rawToken) {
        refreshTokenRepository.deleteByTokenHash(hash(rawToken));
    }

    @Override
    @Transactional
    public void revokeAll(Long memberId) {
        refreshTokenRepository.deleteAllByMemberId(memberId);
    }

    @Override
    @Transactional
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
