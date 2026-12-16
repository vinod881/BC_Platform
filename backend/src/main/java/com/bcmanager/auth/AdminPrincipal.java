package com.bcmanager.auth;

import com.bcmanager.admin.AdminRole;

/** The signed-in admin as seen by controllers and services. */
public record AdminPrincipal(Long id, String username, AdminRole role) {
}
