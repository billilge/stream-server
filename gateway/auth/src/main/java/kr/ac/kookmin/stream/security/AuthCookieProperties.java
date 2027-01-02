package kr.ac.kookmin.stream.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 토큰 쿠키 속성. 쿠키를 쓰는 api 모듈이 읽으므로 공개 패키지에 둔다.
 *
 * @param secure   로컬 http(안드로이드 에뮬레이터의 10.0.2.2 등)에서만 끈다
 * @param sameSite 다른 사이트에서 보낸 POST·PATCH·DELETE에 쿠키가 붙지 않아야 하므로 Lax 이상으로 둔다
 * @param domain   비우면 응답한 호스트에만 붙는다
 */
@ConfigurationProperties(prefix = "auth.cookie")
public record AuthCookieProperties(
    @DefaultValue("true") boolean secure,
    @DefaultValue("Lax") String sameSite,
    @DefaultValue("") String domain
) {}
