package kr.ac.kookmin.stream.api.admin.core.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import kr.ac.kookmin.stream.api.admin.AdminApiUser;
import kr.ac.kookmin.stream.api.admin.core.auth.request.AdminLoginRequest;
import kr.ac.kookmin.stream.api.admin.core.auth.request.SharedPasswordChangeRequest;
import kr.ac.kookmin.stream.api.admin.core.auth.response.AdminLoginResponse;
import kr.ac.kookmin.stream.api.common.dto.ApiResponse;
import kr.ac.kookmin.stream.api.common.openapi.ApiErrorCode;
import kr.ac.kookmin.stream.auth.domain.admin.domain.AdminAuthErrorCode;
import kr.ac.kookmin.stream.common.CommonErrorCode;

/**
 * 운영진 인증 API의 문서 명세. 구현은 {@link AdminAuthController}가 맡는다.
 */
@Tag(name = "운영진 인증", description = "운영진 콘솔 로그인·공용 비밀번호 관리")
public interface AdminAuthApi {

    /** 학번 + 공용 비밀번호 로그인. 인증 없이 호출한다. */
    @Operation(summary = "운영진 로그인",
        description = """
            학번과 운영진 공용 비밀번호로 로그인한다. role이 ADMIN인 회원만 로그인할 수 있다.
            학생회 부서가 없는 운영진도 로그인할 수 있고, 이때 councilDepartment는 null이며 모든 부서 권한을 갖는다.
            회원이 없거나, 운영진이 아니거나, 비밀번호가 틀리면 모두 INVALID_ADMIN_CREDENTIALS로 응답한다.
            accessToken이 만료되면 refreshToken으로 POST /v1/auth/refresh를 불러 다시 받는다.""")
    @ApiErrorCode(type = CommonErrorCode.class, codes = {"INVALID_INPUT", "RATE_LIMIT_EXCEEDED", "SERVICE_UNAVAILABLE"})
    @ApiErrorCode(type = AdminAuthErrorCode.class, codes = {"INVALID_ADMIN_CREDENTIALS"})
    ApiResponse<AdminLoginResponse> login(AdminLoginRequest request);

    /** 공용 비밀번호 변경. 회장단과 부서가 없는 운영진만 바꿀 수 있다. */
    @Operation(summary = "운영진 공용 비밀번호 변경",
        description = """
            현재 공용 비밀번호를 확인한 뒤 새 비밀번호로 바꾼다. 회장단과 부서가 없는 운영진만 호출할 수 있다.
            새 비밀번호는 8~16자의 영문·숫자·기호만 쓸 수 있다. 운영진 로그인으로 받은 리프레시 토큰은 모두 지워진다(요청한 운영진 포함). 학생 앱 로그인 토큰과 이미 발급된 accessToken(최대 1시간)은 그대로다.""")
    @ApiErrorCode(type = CommonErrorCode.class, codes = {"INVALID_INPUT", "FORBIDDEN", "SERVICE_UNAVAILABLE"})
    @ApiErrorCode(type = AdminAuthErrorCode.class, codes = {"ADMIN_PASSWORD_MISMATCH"})
    ApiResponse<Void> changeSharedPassword(AdminApiUser apiUser, SharedPasswordChangeRequest request);
}
