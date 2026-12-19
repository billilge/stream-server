package kr.ac.kookmin.stream.ratelimit;

/**
 * 요청 횟수를 무엇을 기준으로 셀지.
 */
public enum RateLimitKeyType {

    /** 로그인한 회원 id. 인증이 필요한 경로에만 쓴다. */
    MEMBER,

    /** 클라이언트 IP. 인증 없이 열린 경로에 쓴다. 교내 와이파이처럼 공인 IP 하나를 여럿이 쓰면 함께 센다. */
    IP
}
