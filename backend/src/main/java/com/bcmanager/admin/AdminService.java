package com.bcmanager.admin;

import com.bcmanager.admin.dto.AdminLookup;
import com.bcmanager.admin.dto.AdminResponse;
import com.bcmanager.admin.dto.CreateAdminRequest;
import com.bcmanager.admin.dto.ResetPasswordRequest;
import com.bcmanager.admin.dto.UpdateAdminRequest;
import com.bcmanager.audit.AuditService;
import com.bcmanager.auth.AdminPrincipal;
import com.bcmanager.auth.PasswordPolicy;
import com.bcmanager.common.exception.BusinessRuleException;
import com.bcmanager.common.exception.ConflictException;
import com.bcmanager.common.exception.ResourceNotFoundException;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {

    private final AdminRepository adminRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminMapper mapper;
    private final AuditService auditService;
    private final Clock clock;

    public AdminService(AdminRepository adminRepository, RefreshTokenRepository refreshTokenRepository,
                        PasswordEncoder passwordEncoder, AdminMapper mapper, AuditService auditService, Clock clock) {
        this.adminRepository = adminRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.mapper = mapper;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<AdminResponse> list() {
        return adminRepository.findAllByOrderByFullNameAsc().stream().map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<AdminLookup> lookup() {
        return adminRepository.findByEnabledTrueOrderByFullNameAsc().stream().map(mapper::toLookup).toList();
    }

    @Transactional
    public AdminResponse create(CreateAdminRequest request) {
        String username = request.username().trim().toLowerCase(Locale.ROOT);
        if (adminRepository.existsByUsernameIgnoreCase(username)) {
            throw new ConflictException("The username '" + username + "' is already taken.");
        }
        PasswordPolicy.check(request.temporaryPassword());
        Admin admin = new Admin();
        admin.setUsername(username);
        admin.setFullName(request.fullName().trim());
        admin.setRole(request.role());
        admin.setPasswordHash(passwordEncoder.encode(request.temporaryPassword()));
        admin.setEnabled(true);
        admin.setMustChangePassword(true);
        Admin saved = adminRepository.save(admin);
        auditService.log("ADMIN_CREATED", "Admin", saved.getId(), "username=" + username + ", role=" + saved.getRole());
        return mapper.toResponse(saved);
    }

    @Transactional
    public AdminResponse update(AdminPrincipal actor, Long id, UpdateAdminRequest request) {
        Admin admin = find(id);
        boolean losesSuperPower = admin.getRole() == AdminRole.SUPER_ADMIN && admin.isEnabled()
                && (request.role() != AdminRole.SUPER_ADMIN || !request.enabled());
        if (losesSuperPower && adminRepository.countByRoleAndEnabledTrue(AdminRole.SUPER_ADMIN) <= 1) {
            throw new BusinessRuleException("At least one enabled super admin must remain.");
        }
        if (actor.id().equals(id) && !request.enabled()) {
            throw new BusinessRuleException("You cannot disable your own account.");
        }
        boolean wasEnabled = admin.isEnabled();
        admin.setFullName(request.fullName().trim());
        admin.setRole(request.role());
        admin.setEnabled(request.enabled());
        if (wasEnabled && !request.enabled()) {
            refreshTokenRepository.revokeAllForAdmin(id, clock.instant());
        }
        Admin saved = adminRepository.save(admin);
        auditService.log("ADMIN_UPDATED", "Admin", id, "role=" + saved.getRole() + ", enabled=" + saved.isEnabled());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void resetPassword(Long id, ResetPasswordRequest request) {
        Admin admin = find(id);
        PasswordPolicy.check(request.temporaryPassword());
        admin.setPasswordHash(passwordEncoder.encode(request.temporaryPassword()));
        admin.setMustChangePassword(true);
        admin.setFailedAttempts(0);
        admin.setLockedUntil(null);
        adminRepository.save(admin);
        refreshTokenRepository.revokeAllForAdmin(id, clock.instant());
        auditService.log("ADMIN_PASSWORD_RESET", "Admin", id, "username=" + admin.getUsername());
    }

    private Admin find(Long id) {
        return adminRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Admin", id));
    }
}
