package com.bcmanager.auth;

import com.bcmanager.common.exception.UnauthorizedException;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class CurrentAdmin {

    private CurrentAdmin() {
    }

    public static Optional<AdminPrincipal> find() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AdminPrincipal principal) {
            return Optional.of(principal);
        }
        return Optional.empty();
    }

    public static AdminPrincipal require() {
        return find().orElseThrow(() -> new UnauthorizedException("Please sign in."));
    }
}
