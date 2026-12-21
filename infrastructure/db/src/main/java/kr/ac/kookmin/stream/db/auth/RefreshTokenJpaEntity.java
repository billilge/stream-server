package kr.ac.kookmin.stream.db.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import kr.ac.kookmin.stream.auth.domain.token.domain.RefreshToken;
import kr.ac.kookmin.stream.auth.domain.token.domain.TokenClient;
import kr.ac.kookmin.stream.db.common.BaseTimeEntity;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@Entity
@Table(
    name = "refresh_tokens",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_refresh_tokens_token_hash", columnNames = {"token_hash"})
    },
    indexes = {
        @Index(name = "idx_refresh_tokens_member_id", columnList = "member_id"),
        @Index(name = "idx_refresh_tokens_client", columnList = "client"),
        @Index(name = "idx_refresh_tokens_expires_at", columnList = "expires_at")
    }
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefreshTokenJpaEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "refresh_token_id")
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TokenClient client;

    @Column(name = "token_hash", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    private RefreshTokenJpaEntity(RefreshToken refreshToken) {
        this.id = refreshToken.getId();
        this.memberId = refreshToken.getMemberId();
        this.client = refreshToken.getClient();
        this.tokenHash = refreshToken.getTokenHash();
        this.expiresAt = refreshToken.getExpiresAt();
    }

    public static RefreshTokenJpaEntity from(RefreshToken refreshToken) {
        return new RefreshTokenJpaEntity(refreshToken);
    }

    public RefreshToken toDomain() {
        return RefreshToken.of(id, memberId, client, tokenHash, expiresAt);
    }
}
