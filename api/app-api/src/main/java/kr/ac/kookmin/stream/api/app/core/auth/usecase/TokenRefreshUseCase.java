package kr.ac.kookmin.stream.api.app.core.auth.usecase;

import kr.ac.kookmin.stream.api.app.core.auth.response.TokenRefreshResponse;
import kr.ac.kookmin.stream.auth.domain.token.domain.RefreshToken;
import kr.ac.kookmin.stream.auth.domain.token.domain.RefreshTokenErrorCode;
import kr.ac.kookmin.stream.auth.domain.token.service.RefreshTokenService;
import kr.ac.kookmin.stream.common.BusinessException;
import kr.ac.kookmin.stream.member.domain.member.domain.Member;
import kr.ac.kookmin.stream.member.domain.member.service.MemberService;
import kr.ac.kookmin.stream.security.AuthTokenIssuer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 리프레시 토큰으로 새 액세스 토큰과 새 리프레시 토큰을 발급한다. 쓴 리프레시 토큰은 지운다.
 * <p>
 * role·학생회 부서는 토큰이 아니라 회원에서 다시 읽는다. 새 토큰은 쓴 토큰의 client를 이어받는다.
 * 한 트랜잭션으로 묶지 않는다. 묶으면 회원이 없을 때 롤백되어 쓴 토큰이 되살아난다.
 */
@Component
@RequiredArgsConstructor
public class TokenRefreshUseCase {

    private final RefreshTokenService refreshTokenService;
    private final MemberService memberService;
    private final AuthTokenIssuer authTokenIssuer;

    public TokenRefreshResponse refresh(String rawRefreshToken) {
        RefreshToken consumed = refreshTokenService.consume(rawRefreshToken);
        // 탈퇴한 회원은 조회되지 않는다
        Member member = memberService.findById(consumed.getMemberId())
            .orElseThrow(() -> new BusinessException(RefreshTokenErrorCode.INVALID_REFRESH_TOKEN));

        String accessToken = authTokenIssuer.issue(member.getId(), member.getRole(), member.getCouncilDepartment());
        String refreshToken = refreshTokenService.issue(member.getId(), consumed.getClient(), authTokenIssuer.refreshTokenExpiresAt());
        return new TokenRefreshResponse(accessToken, refreshToken);
    }
}
