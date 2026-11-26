package com.example.smartfridge.services;

import com.example.smartfridge.dtos.ChangePasswordRequestDto;
import com.example.smartfridge.dtos.UserResponseDto;
import com.example.smartfridge.entities.User;
import com.example.smartfridge.exceptions.InvalidOldPasswordException;
import com.example.smartfridge.exceptions.PasswordReuseException;
import com.example.smartfridge.mappers.UserMapper;
import com.example.smartfridge.repositories.UserRepository;
import com.example.smartfridge.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AccountService.class);

    private final UserUtils userUtils;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;
    private final RefreshTokenService refreshTokenService;

    @Transactional(readOnly = true)
    public UserResponseDto getCurrentUser() {
        User user = userUtils.getUserFromAuthentication();
        return userMapper.toUserResponseDto(user);
    }

    @Transactional
    public void changePassword(ChangePasswordRequestDto request) {
        User user = userUtils.getUserFromAuthentication();
        String newPassword = request.newPassword();
        String oldPassword = request.oldPassword();
        if (newPassword.equals(oldPassword)) {
            throw new PasswordReuseException("New password cannot be the same as the old password.");
        }
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            LOGGER.warn("Password change rejected, wrong current password: userId={}", user.getId());
            throw new InvalidOldPasswordException("Old password is incorrect.");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        // End every existing session: access tokens through the version bump, refresh tokens by revoking them.
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.save(user);
        refreshTokenService.revokeAll(user);
        LOGGER.info("Password changed, all sessions ended: userId={}", user.getId());
    }
}
