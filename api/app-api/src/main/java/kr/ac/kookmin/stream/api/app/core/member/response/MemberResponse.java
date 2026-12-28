package kr.ac.kookmin.stream.api.app.core.member.response;

import kr.ac.kookmin.stream.common.Role;
import kr.ac.kookmin.stream.member.domain.member.domain.Member;

public record MemberResponse(
    String name,
    // 이메일을 등록하지 않은 회원은 null이다
    String email,
    // 하이픈 없이 숫자만 내려준다. 저장된 형식 그대로다
    String phoneNumber,
    // 웹이 토큰을 읽지 못하므로 관리자 탭 표시를 이 값으로 정한다
    Role role,
    // 로그인 응답의 signUpRequired와 같다. 새로고침·스택 화면에서 가입 화면으로 보낼지 정한다
    boolean signUpRequired
) {
    public static MemberResponse from(Member member, boolean isSignedUp) {
        return new MemberResponse(member.getName(), member.getEmail(), member.getPhoneNumber(), member.getRole(), !isSignedUp);
    }
}
