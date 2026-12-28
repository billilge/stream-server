package kr.ac.kookmin.stream.api.app.core.member;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import kr.ac.kookmin.stream.api.app.AppApiUser;
import kr.ac.kookmin.stream.api.app.core.member.request.FcmTokenUpdateRequest;
import kr.ac.kookmin.stream.api.app.core.member.request.MemberSignUpRequest;
import kr.ac.kookmin.stream.api.app.core.member.request.PhoneNumberUpdateRequest;
import kr.ac.kookmin.stream.api.app.core.member.response.MemberResponse;
import kr.ac.kookmin.stream.api.common.dto.ApiResponse;
import kr.ac.kookmin.stream.api.common.openapi.ApiErrorCode;
import kr.ac.kookmin.stream.common.CommonErrorCode;
import kr.ac.kookmin.stream.member.domain.member.domain.MemberErrorCode;
import kr.ac.kookmin.stream.member.domain.verification.domain.EmailVerificationErrorCode;

/**
 * 학생 앱 회원 API의 문서 명세. 구현은 {@link AppMemberController}가 맡는다.
 */
@Tag(name = "회원", description = "학생 앱 내 정보 조회·회원가입·FCM 토큰 등록·전화번호 변경")
public interface AppMemberApi {

    /** 회원가입. 로그인 응답의 signUpRequired가 true인 회원이 전화번호·이메일과 약관 동의 여부를 등록한다. */
    /** 내 정보 조회. 설정 화면의 계정 정보 카드가 쓴다. */
    @Operation(summary = "내 정보 조회",
        description = """
            로그인한 회원의 이름·이메일·전화번호·역할·가입 완료 여부를 조회한다.
            전화번호는 하이픈 없이 숫자만 내려준다. 이메일이 등록되지 않은 회원은 email이 null이다.
            role은 STUDENT 또는 ADMIN이다. 회원 정보에서 읽으므로 운영진 지정·해제가 액세스 토큰 만료를 기다리지 않고 바로 보인다.
            signUpRequired가 true면 회원가입(전화번호·이메일·필수 약관 동의)이 필요하다.""")
    @ApiErrorCode(type = MemberErrorCode.class, codes = {"MEMBER_NOT_FOUND"})
    ApiResponse<MemberResponse> getMe(AppApiUser apiUser);

    /** 회원가입. 로그인 응답의 signUpRequired가 true인 회원이 전화번호와 약관 동의 여부를 등록한다. */
    @Operation(summary = "회원가입",
        description = """
            로그인한 회원의 전화번호·이메일과 약관 동의 여부를 저장한다.
            전화번호는 하이픈을 넣어도 되고 빼도 된다. 필수 약관(PRIVACY_POLICY, TERMS_OF_SERVICE)에 모두 동의해야 한다.
            이메일은 이메일 인증 API로 인증을 마친 뒤 30분 안에 같은 이메일로 보내야 한다.
            회원 정보에 이미 있는 이메일(이관 회원 등)은 인증 없이 그대로 보낼 수 있다.
            가입하면 알림 설정이 모두 켜진 상태로 만들어진다.""")
    @ApiErrorCode(type = CommonErrorCode.class, codes = {"INVALID_INPUT"})
    @ApiErrorCode(type = MemberErrorCode.class, codes = {
        "MEMBER_NOT_FOUND",
        "REQUIRED_TERMS_NOT_AGREED",
        "ALREADY_SIGNED_UP",
        "PHONE_NUMBER_ALREADY_EXISTS",
        "EMAIL_ALREADY_EXISTS"
    })
    @ApiErrorCode(type = EmailVerificationErrorCode.class, codes = {"EMAIL_NOT_VERIFIED"})
    ApiResponse<Void> signUp(AppApiUser apiUser, MemberSignUpRequest request);

    /** FCM 토큰 등록. 앱이 Firebase에서 받은 등록 토큰을 로그인한 회원에게 저장한다. */
    @Operation(summary = "FCM 토큰 등록",
        description = """
            로그인한 회원의 FCM 등록 토큰을 저장한다. 로그인 직후와 토큰이 갱신될 때(onTokenRefresh) 호출한다.
            같은 토큰을 가진 다른 회원이 있으면 그 회원의 토큰은 지운다(한 기기에서 계정을 바꾼 경우).""")
    @ApiErrorCode(type = CommonErrorCode.class, codes = {"INVALID_INPUT"})
    @ApiErrorCode(type = MemberErrorCode.class, codes = {"MEMBER_NOT_FOUND"})
    ApiResponse<Void> updateFcmToken(AppApiUser apiUser, FcmTokenUpdateRequest request);

    /** 전화번호 변경. 로그인한 회원이 자기 전화번호를 바꾼다. */
    @Operation(summary = "전화번호 변경",
        description = """
            로그인한 회원의 전화번호를 바꾼다. 전화번호는 하이픈을 넣어도 되고 빼도 된다.
            지금 쓰는 번호와 같으면 바꾸지 않고 성공으로 응답한다. 다른 회원이 쓰는 번호로는 바꿀 수 없다.""")
    @ApiErrorCode(type = CommonErrorCode.class, codes = {"INVALID_INPUT"})
    @ApiErrorCode(type = MemberErrorCode.class, codes = {"MEMBER_NOT_FOUND", "PHONE_NUMBER_ALREADY_EXISTS"})
    ApiResponse<Void> updatePhoneNumber(AppApiUser apiUser, PhoneNumberUpdateRequest request);

    /** 회원 탈퇴. 로그인한 회원이 스스로 탈퇴한다. */
    @Operation(summary = "회원 탈퇴",
        description = """
            로그인한 회원을 탈퇴시킨다. 진행 중인 대여·신청이 있어도 막지 않고, 운영진도 탈퇴할 수 있다.
            탈퇴하면 FCM 토큰을 지워 알림이 더 가지 않고, 연결된 학교 계정도 끊는다.
            같은 학교 계정으로 다시 로그인하면 새 회원으로 가입되어 회원가입부터 다시 해야 한다.
            지난 대여·신청 기록은 남고, 운영진 화면에는 탈퇴한 회원으로 표시된다.
            이미 발급된 액세스 토큰은 만료될 때까지 남으므로, 앱은 탈퇴 성공 뒤 저장한 토큰을 지우고 로그인 화면으로 보낸다.""")
    @ApiErrorCode(type = CommonErrorCode.class, codes = {"SERVICE_UNAVAILABLE"})
    @ApiErrorCode(type = MemberErrorCode.class, codes = {"MEMBER_NOT_FOUND"})
    ApiResponse<Void> withdraw(AppApiUser apiUser);
}
