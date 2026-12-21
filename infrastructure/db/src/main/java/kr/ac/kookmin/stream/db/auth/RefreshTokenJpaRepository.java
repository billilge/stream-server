package kr.ac.kookmin.stream.db.auth;

import java.time.LocalDateTime;
import java.util.Optional;
import kr.ac.kookmin.stream.auth.domain.token.domain.TokenClient;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

// 삭제는 모두 벌크 DELETE다. 파생 delete는 행을 읽어 한 건씩 지워 영향 행 수로 동시 사용을 가를 수 없다
public interface RefreshTokenJpaRepository extends JpaRepository<RefreshTokenJpaEntity, Long> {

    Optional<RefreshTokenJpaEntity> findByTokenHash(String tokenHash);

    @Modifying
    @Query("DELETE FROM RefreshTokenJpaEntity r WHERE r.tokenHash = :tokenHash")
    int deleteByTokenHash(@Param("tokenHash") String tokenHash);

    @Modifying
    @Query("DELETE FROM RefreshTokenJpaEntity r WHERE r.memberId = :memberId")
    void deleteAllByMemberId(@Param("memberId") Long memberId);

    @Modifying
    @Query("DELETE FROM RefreshTokenJpaEntity r WHERE r.client = :client")
    void deleteAllByClient(@Param("client") TokenClient client);

    @Modifying
    @Query("DELETE FROM RefreshTokenJpaEntity r WHERE r.expiresAt < :before")
    int deleteAllByExpiresAtBefore(@Param("before") LocalDateTime before);
}
