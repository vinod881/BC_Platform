package com.bcmanager.admin;

import com.bcmanager.admin.dto.AdminLookup;
import com.bcmanager.admin.dto.AdminResponse;
import com.bcmanager.admin.dto.CreateAdminRequest;
import com.bcmanager.admin.dto.ResetPasswordRequest;
import com.bcmanager.admin.dto.UpdateAdminRequest;
import com.bcmanager.auth.CurrentAdmin;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admins")
@Tag(name = "Admins")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    /** Names of enabled admins, used by the "paid to" dropdown. Any admin may read it. */
    @GetMapping("/lookup")
    public List<AdminLookup> lookup() {
        return adminService.lookup();
    }

    @GetMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public List<AdminResponse> list() {
        return adminService.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public AdminResponse create(@Valid @RequestBody CreateAdminRequest request) {
        return adminService.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public AdminResponse update(@PathVariable Long id, @Valid @RequestBody UpdateAdminRequest request) {
        return adminService.update(CurrentAdmin.require(), id, request);
    }

    @PostMapping("/{id}/reset-password")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Void> resetPassword(@PathVariable Long id, @Valid @RequestBody ResetPasswordRequest request) {
        adminService.resetPassword(id, request);
        return ResponseEntity.noContent().build();
    }
}
