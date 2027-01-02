package kr.ac.kookmin.stream.api.app.core.auth.usecase;

public record AuthTokens(
    String accessToken,
    String refreshToken
) {}
