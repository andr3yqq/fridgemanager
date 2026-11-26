package com.example.smartfridge.services;

import com.example.smartfridge.dtos.AuthResponseDto;
import com.example.smartfridge.dtos.LoginRequestDto;
import com.example.smartfridge.dtos.RegisterRequestDto;
import com.example.smartfridge.entities.User;
import com.example.smartfridge.enums.Role;
import com.example.smartfridge.exceptions.InvalidRefreshTokenException;
import com.example.smartfridge.exceptions.UserAlreadyExistsException;
import com.example.smartfridge.mappers.UserMapper;
import com.example.smartfridge.repositories.UserRepository;
import com.example.smartfridge.security.JwtProvider;
import com.example.smartfridge.security.RateLimiter;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final AuthenticationManager authenticationManager;
    private final RefreshTokenService refreshTokenService;
    private final RateLimiter rateLimiter;

    @Transactional
    public AuthResponseDto login(LoginRequestDto request) {
        // Per-username limit on top of the per-address filter, so one account cannot be guessed from many addresses.
        rateLimiter.check("login-user " + request.username().strip().toLowerCase(Locale.ROOT));
        Authentication auth;
        try {
            auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.username(), request.password()));
        } catch (AuthenticationException e) {
            // The reason stays in the log; the client only ever learns "invalid username or password".
            LOGGER.warn(
                    "Login failed: username={}, reason={}",
                    request.username(),
                    e.getClass().getSimpleName());
            throw e;
        }
        User user = (User) auth.getPrincipal();
        LOGGER.info("Login succeeded: userId={}", user.getId());
        return newSession(user);
    }

    @Transactional
    public AuthResponseDto register(RegisterRequestDto request) {
        String username = request.username().trim();
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByUsername(username)) {
            throw new UserAlreadyExistsException("Username is already taken.");
        }
        if (userRepository.existsByEmail(email)) {
            throw new UserAlreadyExistsException("Email is already taken.");
        }

        User user =
                User.builder().username(username).email(email).role(Role.USER).build();
        user.setPassword(passwordEncoder.encode(request.password()));
        userRepository.saveAndFlush(user);
        LOGGER.info("User registered: userId={}", user.getId());

        return newSession(user);
    }

    /** Exchanges a refresh token for a new access token and a new refresh token. The old one stops working. */
    // No rollback on a rejected token: when reuse of a token is detected, revoking the user's sessions must stick.
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public AuthResponseDto refresh(String refreshToken) {
        return newSession(refreshTokenService.consume(refreshToken));
    }

    public void logout(String refreshToken) {
        refreshTokenService.revoke(refreshToken);
    }

    private AuthResponseDto newSession(User user) {
        String accessToken = jwtProvider.generateToken(user.getUsername(), user.getTokenVersion());
        AuthResponseDto response = userMapper.toAuthResponseDto(user, accessToken);
        response.setExpiresIn(jwtProvider.accessTokenTtlSeconds());
        response.setRefreshToken(refreshTokenService.issue(user));
        return response;
    }
}
