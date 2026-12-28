package kr.ac.kookmin.stream.security;

public record AuthTokens(
    String accessToken,
    String refreshToken
) {}
