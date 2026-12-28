package kr.ac.kookmin.stream.api.app.core.member.usecase;

import kr.ac.kookmin.stream.auth.domain.oauth.service.OAuthService;
import kr.ac.kookmin.stream.auth.domain.token.service.RefreshTokenService;
import kr.ac.kookmin.stream.member.domain.member.service.MemberService;
import kr.ac.kookmin.stream.welfare.domain.fee.service.PayerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class MemberWithdrawUseCase {

    private final MemberService memberService;
    private final OAuthService oauthService;
    private final PayerService payerService;
    private final RefreshTokenService refreshTokenService;

    // 로그인은 provider 계정에 연결된 회원 ID로 회원을 찾으므로, 연결이 남으면 탈퇴한 회원을 찾다가 다시 로그인할 수 없다.
    // 납부자 명부 행도 탈퇴한 회원에 묶여 있으면 다시 가입한 회원과 연결되지 않는다.
    // 남은 리프레시 토큰은 모든 기기에서 지운다. 재발급도 탈퇴한 회원을 막지만 만료될 때까지 남지 않게 한다.
    // 회원 탈퇴와 연결 해제를 한 트랜잭션으로 묶는다. 토큰은 Valkey라 트랜잭션 밖이지만, 마지막에 지워 실패하면 탈퇴도 롤백된다
    @Transactional
    public void withdraw(Long memberId) {
        memberService.withdraw(memberId);
        oauthService.unlinkAll(memberId);
        payerService.unlinkMember(memberId);
        refreshTokenService.revokeAll(memberId);
    }
}
