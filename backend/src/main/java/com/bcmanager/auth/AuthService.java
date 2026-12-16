package com.bcmanager.auth;

import com.bcmanager.admin.Admin;
import com.bcmanager.admin.AdminRepository;
import com.bcmanager.admin.RefreshToken;
import com.bcmanager.admin.RefreshTokenRepository;
import com.bcmanager.audit.AuditService;
import com.bcmanager.auth.dto.AuthResult;
import com.bcmanager.auth.dto.ChangePasswordRequest;
import com.bcmanager.auth.dto.LoginRequest;
import com.bcmanager.auth.dto.MeResponse;
import com.bcmanager.auth.dto.TokenResponse;
import com.bcmanager.common.exception.BadRequestException;
import com.bcmanager.common.exception.UnauthorizedException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final String BAD_LOGIN = "Invalid username or password.";

    private final AdminRepository adminRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final SecurityProperties properties;
    private final AuditService auditService;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final String dummyHash;

    public AuthService(AdminRepository adminRepository, RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder, JwtService jwtService, SecurityProperties properties,
                       AuditService auditService, Clock clock) {
        this.adminRepository = adminRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.properties = properties;
        this.auditService = auditService;
        this.clock = clock;
        // Checked against unknown usernames so that response time does not reveal whether a username exists.
        this.dummyHash = passwordEncoder.encode("not-a-real-password");
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthResult login(LoginRequest request) {
        String username = request.username().trim().toLowerCase(Locale.ROOT);
        Instant now = clock.instant();
        Admin admin = adminRepository.findByUsernameIgnoreCase(username).orElse(null);
        if (admin == null) {
            passwordEncoder.matches(request.password(), dummyHash);
            auditService.logAs(username, "LOGIN_FAILED", "Admin", null, "Unknown username.");
            throw new UnauthorizedException(BAD_LOGIN);
        }
        if (!admin.isEnabled()) {
            auditService.logAs(username, "LOGIN_FAILED", "Admin", admin.getId(), "Account is disabled.");
            throw new UnauthorizedException(BAD_LOGIN);
        }
        if (admin.getLockedUntil() != null && admin.getLockedUntil().isAfter(now)) {
            auditService.logAs(username, "LOGIN_BLOCKED", "Admin", admin.getId(), "Account is temporarily locked.");
            throw new UnauthorizedException("Too many failed attempts. Please try again in a few minutes.");
        }
        if (!passwordEncoder.matches(request.password(), admin.getPasswordHash())) {
            int failed = admin.getFailedAttempts() + 1;
            if (failed >= properties.maxFailedAttempts()) {
                admin.setLockedUntil(now.plus(properties.lockDuration()));
                admin.setFailedAttempts(0);
                auditService.logAs(username, "ACCOUNT_LOCKED", "Admin", admin.getId(), "Too many failed sign-ins.");
            } else {
                admin.setFailedAttempts(failed);
            }
            adminRepository.save(admin);
            auditService.logAs(username, "LOGIN_FAILED", "Admin", admin.getId(), "Wrong password.");
            throw new UnauthorizedException(BAD_LOGIN);
        }
        admin.setFailedAttempts(0);
        admin.setLockedUntil(null);
        admin.setLastLoginAt(now);
        adminRepository.save(admin);
        auditService.logAs(username, "LOGIN", "Admin", admin.getId(), null);
        return issue(admin);
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthResult refresh(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new UnauthorizedException("Your session has ended. Please sign in again.");
        }
        Instant now = clock.instant();
        RefreshToken stored = refreshTokenRepository.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> new UnauthorizedException("Your session has ended. Please sign in again."));
        Admin admin = stored.getAdmin();
        if (stored.getRevokedAt() != null) {
            // A token that was already used is being presented again: treat the whole session family as stolen.
            refreshTokenRepository.revokeAllForAdmin(admin.getId(), now);
            auditService.logAs(admin.getUsername(), "REFRESH_REUSE_DETECTED", "Admin", admin.getId(),
                    "All sessions were signed out.");
            throw new UnauthorizedException("Your session has ended. Please sign in again.");
        }
        if (stored.getExpiresAt().isBefore(now) || !admin.isEnabled()) {
            throw new UnauthorizedException("Your session has ended. Please sign in again.");
        }
        stored.setRevokedAt(now);
        refreshTokenRepository.save(stored);
        return issue(admin);
    }

    @Transactional
    public void logout(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHash(hash(rawToken)).ifPresent(token -> {
            if (token.getRevokedAt() == null) {
                token.setRevokedAt(clock.instant());
                refreshTokenRepository.save(token);
                auditService.logAs(token.getAdmin().getUsername(), "LOGOUT", "Admin", token.getAdmin().getId(), null);
            }
        });
    }

    @Transactional(readOnly = true)
    public MeResponse me(AdminPrincipal principal) {
        Admin admin = adminRepository.findById(principal.id())
                .orElseThrow(() -> new UnauthorizedException("Please sign in again."));
        return toMe(admin);
    }

    @Transactional
    public void changePassword(AdminPrincipal principal, ChangePasswordRequest request) {
        Admin admin = adminRepository.findById(principal.id())
                .orElseThrow(() -> new UnauthorizedException("Please sign in again."));
        if (!passwordEncoder.matches(request.currentPassword(), admin.getPasswordHash())) {
            throw new BadRequestException("The current password is not correct.");
        }
        if (request.currentPassword().equals(request.newPassword())) {
            throw new BadRequestException("The new password must be different from the current one.");
        }
        PasswordPolicy.check(request.newPassword());
        admin.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        admin.setMustChangePassword(false);
        adminRepository.save(admin);
        refreshTokenRepository.revokeAllForAdmin(admin.getId(), clock.instant());
        auditService.log("PASSWORD_CHANGED", "Admin", admin.getId(), null);
    }

    private AuthResult issue(Admin admin) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        RefreshToken token = new RefreshToken();
        token.setAdmin(admin);
        token.setTokenHash(hash(raw));
        token.setExpiresAt(clock.instant().plus(properties.refreshTokenTtl()));
        refreshTokenRepository.save(token);
        TokenResponse body = new TokenResponse(jwtService.createAccessToken(admin), jwtService.accessTokenSeconds(), toMe(admin));
        return new AuthResult(body, raw);
    }

    private static MeResponse toMe(Admin a) {
        return new MeResponse(a.getId(), a.getUsername(), a.getFullName(), a.getRole(), a.isMustChangePassword());
    }

    static String hash(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available.", ex);
        }
    }
}
