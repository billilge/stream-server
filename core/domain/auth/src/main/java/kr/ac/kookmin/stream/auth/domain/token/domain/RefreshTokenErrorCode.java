package kr.ac.kookmin.stream.auth.domain.token.domain;

import kr.ac.kookmin.stream.common.ErrorCode;
import kr.ac.kookmin.stream.common.ErrorStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.Accessors;

@Getter
@Accessors(fluent = true)
@AllArgsConstructor
public enum RefreshTokenErrorCode implements ErrorCode {

    // 없는 토큰·만료된 토큰·이미 쓴 토큰·탈퇴한 회원을 구분하지 않는다. 어느 경우든 클라이언트는 다시 로그인한다
    INVALID_REFRESH_TOKEN(ErrorStatus.UNAUTHORIZED, "로그인이 만료되었습니다. 다시 로그인해 주세요.");

    private final int status;
    private final String message;
}
