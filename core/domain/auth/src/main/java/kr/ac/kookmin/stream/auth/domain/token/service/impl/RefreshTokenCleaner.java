package kr.ac.kookmin.stream.auth.domain.token.service.impl;

import java.time.LocalDateTime;
import kr.ac.kookmin.stream.auth.domain.token.repository.RefreshTokenRepository;
import kr.ac.kookmin.stream.common.DateUtil;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 만료된 리프레시 토큰을 지운다. 로그아웃 없이 앱을 지운 기기의 토큰이 여기서 정리된다.
 */
@Component
@RequiredArgsConstructor
class RefreshTokenCleaner {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenCleaner.class);

    private final RefreshTokenRepository refreshTokenRepository;

    // 요청이 적은 새벽에 돈다
    @Scheduled(cron = "0 0 4 * * *", zone = "Asia/Seoul")
    @Transactional
    public void deleteExpired() {
        LocalDateTime now = LocalDateTime.now(DateUtil.KST);
        int deleted = refreshTokenRepository.deleteAllByExpiresAtBefore(now);
        log.info("만료 리프레시 토큰 정리: deleted={}, before={}", deleted, now);
    }
}
