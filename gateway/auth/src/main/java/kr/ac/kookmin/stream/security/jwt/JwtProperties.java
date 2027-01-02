package kr.ac.kookmin.stream.security.jwt;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
    String secretKey,
    String issuer,
    long accessTokenExpiry,
    Duration refreshTokenExpiry
) {}
