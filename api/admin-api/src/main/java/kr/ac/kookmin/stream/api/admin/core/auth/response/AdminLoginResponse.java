package kr.ac.kookmin.stream.api.admin.core.auth.response;

import kr.ac.kookmin.stream.common.CouncilDepartment;

/**
 * @param refreshToken 액세스 토큰이 만료되면 새 토큰을 받을 때 쓴다. 로그인한 기기마다 따로 발급된다
 */
public record AdminLoginResponse(
    String accessToken,
    String refreshToken,
    String name,
    CouncilDepartment councilDepartment
) {}
