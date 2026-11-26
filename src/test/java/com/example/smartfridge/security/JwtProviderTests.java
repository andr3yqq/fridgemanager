package com.example.smartfridge.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.smartfridge.config.SecurityProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.IncorrectClaimException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.security.SignatureException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;

class JwtProviderTests {

    private static final Instant NOW = Instant.parse("2026-09-20T10:00:00Z");
    private static final Duration ACCESS_TTL = Duration.ofMinutes(15);

    private static String randomSecret() {
        byte[] key = new byte[48];
        new SecureRandom().nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }

    private static JwtProvider provider(String secret, String issuer, Instant now) {
        SecurityProperties properties = new SecurityProperties(
                new SecurityProperties.Jwt(secret, issuer, ACCESS_TTL, Duration.ofDays(14)),
                new SecurityProperties.Cors(List.of("http://localhost:3000")),
                new SecurityProperties.RateLimit(10, Duration.ofMinutes(1)),
                DataSize.ofKilobytes(256));
        return new JwtProvider(properties, Clock.fixed(now, ZoneOffset.UTC));
    }

    @Test
    void issuedTokenCarriesSubjectIssuerVersionAndExpiry() {
        JwtProvider provider = provider(randomSecret(), "smartfridge", NOW);

        Claims claims = provider.parseClaims(provider.generateToken("alice", 3));

        assertEquals("alice", claims.getSubject());
        assertEquals("smartfridge", claims.getIssuer());
        assertEquals(3, claims.get(JwtProvider.TOKEN_VERSION_CLAIM, Integer.class));
        assertEquals(NOW.plus(ACCESS_TTL), claims.getExpiration().toInstant());
        assertEquals(900, provider.accessTokenTtlSeconds());
    }

    @Test
    void expiredTokenIsRejected() {
        String secret = randomSecret();
        String token = provider(secret, "smartfridge", NOW).generateToken("alice", 0);

        JwtProvider later = provider(secret, "smartfridge", NOW.plus(ACCESS_TTL).plusSeconds(1));

        assertThrows(ExpiredJwtException.class, () -> later.parseClaims(token));
    }

    @Test
    void tokenIsStillValidJustBeforeItExpires() {
        String secret = randomSecret();
        String token = provider(secret, "smartfridge", NOW).generateToken("alice", 0);

        JwtProvider later = provider(secret, "smartfridge", NOW.plus(ACCESS_TTL).minusSeconds(1));

        assertEquals("alice", later.parseClaims(token).getSubject());
    }

    @Test
    void tokenFromAnotherIssuerIsRejectedEvenWithTheSameKey() {
        String secret = randomSecret();
        String token = provider(secret, "some-other-service", NOW).generateToken("alice", 0);

        assertThrows(
                IncorrectClaimException.class,
                () -> provider(secret, "smartfridge", NOW).parseClaims(token));
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        String token = provider(randomSecret(), "smartfridge", NOW).generateToken("alice", 0);

        assertThrows(
                SignatureException.class,
                () -> provider(randomSecret(), "smartfridge", NOW).parseClaims(token));
    }

    @Test
    void tamperedTokenIsRejected() {
        JwtProvider provider = provider(randomSecret(), "smartfridge", NOW);
        String token = provider.generateToken("alice", 0);
        String[] parts = token.split("\\.");
        String forgedPayload = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString("{\"sub\":\"admin\",\"iss\":\"smartfridge\",\"ver\":0,\"exp\":99999999999}".getBytes());

        assertThrows(JwtException.class, () -> provider.parseClaims(parts[0] + "." + forgedPayload + "." + parts[2]));
    }

    @Test
    void unsignedTokenIsRejected() {
        JwtProvider provider = provider(randomSecret(), "smartfridge", NOW);
        String header = Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"none\"}".getBytes());
        String payload = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString("{\"sub\":\"alice\",\"iss\":\"smartfridge\",\"ver\":0}".getBytes());

        assertThrows(JwtException.class, () -> provider.parseClaims(header + "." + payload + "."));
    }
}
