package kr.ac.kookmin.stream.security.jwt;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import kr.ac.kookmin.stream.security.AuthCookies;
import kr.ac.kookmin.stream.security.PublicEndpoints;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtProvider jwtProvider;

    public static JwtAuthFilter of(JwtProvider jwtProvider) {
        return new JwtAuthFilter(jwtProvider);
    }

    // 만료된 액세스 토큰을 붙인 채 재발급을 불러도 401이 나지 않게 한다
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return PublicEndpoints.TOKEN.matches(request.getRequestURI());
    }

    // 헤더(운영진 콘솔)를 먼저 보고, 없으면 액세스 쿠키(학생 웹)를 본다.
    // 쿠키는 모든 요청에 저절로 붙으므로 잘못된 쿠키는 401로 막지 않고 인증 없이 넘긴다. 인증이 필요한 API는 그대로 401이다
    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        String headerToken = resolveHeaderToken(request);
        if (headerToken != null) {
            authenticate(headerToken, jwtProvider.parse(headerToken));
        } else {
            AuthCookies.read(request, AuthCookies.ACCESS_TOKEN).ifPresent(this::authenticateIfValid);
        }
        filterChain.doFilter(request, response);
    }

    private void authenticateIfValid(String cookieToken) {
        try {
            authenticate(cookieToken, jwtProvider.parse(cookieToken));
        } catch (InvalidTokenException ignored) {
            // 인증 없이 넘긴다
        }
    }

    private void authenticate(String token, JwtPayload payload) {
        SecurityContextHolder.getContext().setAuthentication(UserAuthentication.of(payload, token));
    }

    private String resolveHeaderToken(HttpServletRequest request) {
        String header = request.getHeader(AUTHORIZATION_HEADER);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return null;
        }
        return header.substring(BEARER_PREFIX.length());
    }
}
