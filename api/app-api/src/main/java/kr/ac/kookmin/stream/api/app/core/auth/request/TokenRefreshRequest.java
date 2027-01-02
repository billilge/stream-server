package kr.ac.kookmin.stream.api.app.core.auth.request;

// 학생 앱·운영진 콘솔용. 학생 웹(브라우저)은 리프레시 쿠키로 보내고 본문을 비운다
public record TokenRefreshRequest(
    String refreshToken
) {}
