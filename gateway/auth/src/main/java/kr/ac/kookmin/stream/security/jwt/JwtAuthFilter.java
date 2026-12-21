package kr.ac.kookmin.stream.security.jwt;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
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

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        String token = resolveToken(request);
        if (token != null) {
            SecurityContextHolder.getContext().setAuthentication(UserAuthentication.of(jwtProvider.parse(token), token));
        }
        filterChain.doFilter(request, response);
    }

    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(AUTHORIZATION_HEADER);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return null;
        }
        return header.substring(BEARER_PREFIX.length());
    }
}
