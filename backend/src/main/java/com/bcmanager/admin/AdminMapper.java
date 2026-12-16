package com.bcmanager.admin;

import com.bcmanager.admin.dto.AdminLookup;
import com.bcmanager.admin.dto.AdminResponse;
import org.springframework.stereotype.Component;

@Component
public class AdminMapper {

    public AdminResponse toResponse(Admin a) {
        return new AdminResponse(a.getId(), a.getUsername(), a.getFullName(), a.getRole(), a.isEnabled(),
                a.isMustChangePassword(), a.getLastLoginAt(), a.getCreatedAt());
    }

    public AdminLookup toLookup(Admin a) {
        return new AdminLookup(a.getId(), a.getFullName());
    }
}
