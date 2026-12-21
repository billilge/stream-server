package kr.ac.kookmin.stream.db.auth;

import java.time.LocalDateTime;
import java.util.Optional;
import kr.ac.kookmin.stream.auth.domain.token.domain.RefreshToken;
import kr.ac.kookmin.stream.auth.domain.token.domain.TokenClient;
import kr.ac.kookmin.stream.auth.domain.token.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class RefreshTokenRepositoryImpl implements RefreshTokenRepository {

    private final RefreshTokenJpaRepository refreshTokenJpaRepository;

    @Override
    public Optional<RefreshToken> findByTokenHash(String tokenHash) {
        return refreshTokenJpaRepository.findByTokenHash(tokenHash).map(RefreshTokenJpaEntity::toDomain);
    }

    @Override
    public RefreshToken save(RefreshToken refreshToken) {
        return refreshTokenJpaRepository.save(RefreshTokenJpaEntity.from(refreshToken)).toDomain();
    }

    @Override
    public int deleteByTokenHash(String tokenHash) {
        return refreshTokenJpaRepository.deleteByTokenHash(tokenHash);
    }

    @Override
    public void deleteAllByMemberId(Long memberId) {
        refreshTokenJpaRepository.deleteAllByMemberId(memberId);
    }

    @Override
    public void deleteAllByClient(TokenClient client) {
        refreshTokenJpaRepository.deleteAllByClient(client);
    }

    @Override
    public int deleteAllByExpiresAtBefore(LocalDateTime before) {
        return refreshTokenJpaRepository.deleteAllByExpiresAtBefore(before);
    }
}
