package kr.ac.kookmin.stream.api.app.core.member.response;

import kr.ac.kookmin.stream.common.Role;
import kr.ac.kookmin.stream.member.domain.member.domain.Member;

public record MemberResponse(
    String name,
    // 이메일을 등록하지 않은 회원은 null이다
    String email,
    // 하이픈 없이 숫자만 내려준다. 저장된 형식 그대로다
    String phoneNumber,
    // 토큰의 role과 달리 운영진 지정·해제가 바로 반영된다
    Role role,
    boolean signUpRequired
) {
    public static MemberResponse from(Member member, boolean isSignedUp) {
        return new MemberResponse(member.getName(), member.getEmail(), member.getPhoneNumber(), member.getRole(), !isSignedUp);
    }
}
