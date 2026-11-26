package com.example.smartfridge.services;

import com.example.smartfridge.config.SecurityProperties;
import com.example.smartfridge.entities.RefreshToken;
import com.example.smartfridge.entities.User;
import com.example.smartfridge.exceptions.InvalidRefreshTokenException;
import com.example.smartfridge.repositories.RefreshTokenRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Refresh tokens are opaque random values. The server stores only their SHA-256 hash, rotates them on every
 * use and can revoke them, which is what makes short-lived access tokens practical.
 */
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final Logger LOGGER = LoggerFactory.getLogger(RefreshTokenService.class);
    private static final int TOKEN_BYTES = 32;

    private final RefreshTokenRepository refreshTokenRepository;
    private final SecurityProperties securityProperties;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    /** @return the new token in clear text; this is the only time it is available */
    @Transactional
    public String issue(User user) {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant now = clock.instant();
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setTokenHash(hash(token));
        refreshToken.setCreatedAt(now);
        refreshToken.setExpiresAt(now.plus(securityProperties.jwt().refreshTokenTtl()));
        refreshTokenRepository.save(refreshToken);
        return token;
    }

    /**
     * Exchanges a refresh token: the presented token is revoked and its owner returned, so the caller can issue
     * a new pair. Presenting a token that was already used means it leaked, so every session of that user ends.
     */
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public User consume(String token) {
        RefreshToken refreshToken = refreshTokenRepository
                .findByTokenHashForUpdate(hash(token))
                .orElseThrow(InvalidRefreshTokenException::new);
        Instant now = clock.instant();
        User user = refreshToken.getUser();
        if (refreshToken.isRevoked()) {
            int revoked = refreshTokenRepository.revokeAllForUser(user, now);
            LOGGER.warn("Refresh token reuse detected: userId={}, revokedSessions={}", user.getId(), revoked);
            throw new InvalidRefreshTokenException();
        }
        if (refreshToken.isExpiredAt(now) || !user.isEnabled() || !user.isAccountNonLocked()) {
            throw new InvalidRefreshTokenException();
        }
        refreshToken.setRevokedAt(now);
        return user;
    }

    /** Logout: ends the session this token belongs to. Unknown tokens are ignored. */
    @Transactional
    public void revoke(String token) {
        refreshTokenRepository
                .findByTokenHashForUpdate(hash(token))
                .filter(refreshToken -> !refreshToken.isRevoked())
                .ifPresent(refreshToken -> refreshToken.setRevokedAt(clock.instant()));
    }

    @Transactional
    public void revokeAll(User user) {
        refreshTokenRepository.revokeAllForUser(user, clock.instant());
    }

    /**
     * Housekeeping. Deleting already expired rows is idempotent, so it is safe when several instances run it
     * at the same time.
     */
    @Scheduled(cron = "${app.security.refresh-token-cleanup-cron:0 30 3 * * *}")
    @Transactional
    public void deleteExpiredTokens() {
        int deleted = refreshTokenRepository.deleteExpiredBefore(clock.instant());
        if (deleted > 0) {
            LOGGER.info("Deleted {} expired refresh tokens", deleted);
        }
    }

    private static String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by every Java platform", e);
        }
    }
}
