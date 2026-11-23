package com.example.smartfridge;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * Runs integration tests against a real PostgreSQL started by Testcontainers, so the Flyway
 * migrations are exercised on the production database engine. Requires a running Docker daemon.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer("postgres:17-alpine");
    }

    /** A fresh signing key per test run, so no secret has to live in the repository. */
    @Bean
    DynamicPropertyRegistrar jwtSecretRegistrar() {
        byte[] key = new byte[48];
        new SecureRandom().nextBytes(key);
        String secret = Base64.getEncoder().encodeToString(key);
        return registry -> {
            registry.add("JWT_SECRET", () -> secret);
            // Every test registers users from the same address; the limit itself is covered by RateLimitIntegrationTests.
            registry.add("AUTH_RATE_LIMIT", () -> 1_000_000);
        };
    }
}
