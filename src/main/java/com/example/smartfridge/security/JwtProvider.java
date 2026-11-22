package com.example.smartfridge.security;

import com.example.smartfridge.config.SecurityProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/** Issues and validates access tokens. Validation checks the signature, the expiry and the issuer. */
@Component
public class JwtProvider {

    /** Claim holding the user's token version; a token whose version is outdated is rejected. */
    public static final String TOKEN_VERSION_CLAIM = "ver";

    private final SecretKey signingKey;
    private final JwtParser jwtParser;
    private final String issuer;
    private final Duration accessTokenTtl;
    private final Clock clock;

    public JwtProvider(SecurityProperties securityProperties, Clock clock) {
        SecurityProperties.Jwt jwt = securityProperties.jwt();
        this.signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwt.secret()));
        this.issuer = jwt.issuer();
        this.accessTokenTtl = jwt.accessTokenTtl();
        this.clock = clock;
        this.jwtParser = Jwts.parser()
                .verifyWith(signingKey)
                .requireIssuer(issuer)
                .clock(() -> Date.from(clock.instant()))
                .build();
    }

    public String generateToken(String username, int tokenVersion) {
        Instant now = clock.instant();
        return Jwts.builder()
                .subject(username)
                .issuer(issuer)
                .claim(TOKEN_VERSION_CLAIM, tokenVersion)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(accessTokenTtl)))
                .signWith(signingKey)
                .compact();
    }

    public long accessTokenTtlSeconds() {
        return accessTokenTtl.toSeconds();
    }

    public Claims parseClaims(String token) {
        return jwtParser
                .parseSignedClaims(token)
                .getPayload();
    }
}
