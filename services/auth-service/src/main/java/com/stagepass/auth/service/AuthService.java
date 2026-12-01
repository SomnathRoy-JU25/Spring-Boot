package com.stagepass.auth.service;

import com.stagepass.auth.domain.AuthProvider;
import com.stagepass.auth.domain.RefreshToken;
import com.stagepass.auth.domain.User;
import com.stagepass.auth.dto.AuthDtos.*;
import com.stagepass.auth.repository.RefreshTokenRepository;
import com.stagepass.auth.repository.UserRepository;
import com.stagepass.common.domain.UserRole;
import com.stagepass.common.exception.BadRequestException;
import com.stagepass.common.exception.ConflictException;
import com.stagepass.common.exception.ResourceNotFoundException;
import com.stagepass.common.exception.UnauthorizedException;
import com.stagepass.common.security.JwtTokenProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final long accessTokenValiditySeconds;
    private final long refreshTokenValiditySeconds;

    public AuthService(UserRepository userRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtTokenProvider jwtTokenProvider,
                       @Value("${stagepass.jwt.access-token-validity-seconds:900}") long accessTokenValiditySeconds,
                       @Value("${stagepass.jwt.refresh-token-validity-seconds:604800}") long refreshTokenValiditySeconds) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.accessTokenValiditySeconds = accessTokenValiditySeconds;
        this.refreshTokenValiditySeconds = refreshTokenValiditySeconds;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw new ConflictException("EMAIL_ALREADY_REGISTERED", "An account with this email already exists");
        }
        UserRole assignedRole = resolveSelfRegistrationRole(request.role());
        User user = new User(
                request.fullName().trim(),
                request.email().trim().toLowerCase(),
                passwordEncoder.encode(request.password()),
                assignedRole,
                AuthProvider.LOCAL
        );
        user = userRepository.save(user);
        log.info("Registered user id={} role={}", user.getId(), user.getRole());
        return issueTokenPair(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> new UnauthorizedException("INVALID_CREDENTIALS", "Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("INVALID_CREDENTIALS", "Invalid email or password");
        }
        return issueTokenPair(user);
    }

    /**
     * Rotates refresh tokens on every use. Presenting a previously revoked refresh token triggers
     * token-reuse defense and revokes all active sessions for that user.
     */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthResponse refresh(RefreshRequest request) {
        String tokenHash = sha256Hex(request.refreshToken());
        RefreshToken existing = refreshTokenRepository.findByTokenHashWithUser(tokenHash)
                .orElseThrow(() -> new UnauthorizedException("INVALID_REFRESH_TOKEN", "Refresh token is invalid"));

        if (existing.isRevoked()) {
            log.warn("Refresh token reuse detected for userId={}; revoking all active sessions",
                    existing.getUser().getId());
            refreshTokenRepository.revokeAllActiveTokensForUser(existing.getUser().getId());
            throw new UnauthorizedException("REFRESH_TOKEN_REUSED", "Session revoked due to token reuse detection");
        }

        if (existing.isExpired()) {
            existing.revoke();
            throw new UnauthorizedException("REFRESH_TOKEN_EXPIRED", "Refresh token has expired");
        }

        existing.revoke();
        return issueTokenPair(existing.getUser());
    }

    @Transactional
    public void logout(RefreshRequest request) {
        String tokenHash = sha256Hex(request.refreshToken());
        refreshTokenRepository.findByTokenHashWithUser(tokenHash).ifPresent(RefreshToken::revoke);
    }

    @Transactional(readOnly = true)
    public UserProfile getProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found"));
        return new UserProfile(user.getId(), user.getFullName(), user.getEmail(), user.getRole());
    }

    private UserRole resolveSelfRegistrationRole(UserRole requestedRole) {
        if (requestedRole == null) {
            return UserRole.CUSTOMER;
        }
        if (requestedRole == UserRole.ADMIN) {
            throw new BadRequestException("ROLE_NOT_ALLOWED", "ADMIN accounts cannot be self-registered");
        }
        return requestedRole;
    }

    private AuthResponse issueTokenPair(User user) {
        String accessToken = jwtTokenProvider.generateAccessToken(user.getId(), user.getEmail(), user.getRole());
        String rawRefreshToken = generateOpaqueToken();
        RefreshToken stored = new RefreshToken(
                user,
                sha256Hex(rawRefreshToken),
                Instant.now().plusSeconds(refreshTokenValiditySeconds)
        );
        refreshTokenRepository.save(stored);

        return new AuthResponse(
                accessToken,
                rawRefreshToken,
                "Bearer",
                accessTokenValiditySeconds,
                new UserProfile(user.getId(), user.getFullName(), user.getEmail(), user.getRole())
        );
    }

    private static String generateOpaqueToken() {
        byte[] bytes = new byte[48];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
