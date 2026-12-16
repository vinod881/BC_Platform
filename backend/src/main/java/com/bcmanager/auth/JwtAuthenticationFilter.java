package com.bcmanager.auth;

import com.bcmanager.admin.Admin;
import com.bcmanager.admin.AdminRepository;
import com.bcmanager.admin.AdminRole;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Reads the bearer token, confirms the admin still exists and is enabled, and signs the request in.
 * An admin who must change the password may only use the /api/auth endpoints until they do.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final AdminRepository adminRepository;
    private final RestErrorWriter errorWriter;

    public JwtAuthenticationFilter(JwtService jwtService, AdminRepository adminRepository, RestErrorWriter errorWriter) {
        this.jwtService = jwtService;
        this.adminRepository = adminRepository;
        this.errorWriter = errorWriter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith(PREFIX)) {
            Optional<AdminPrincipal> parsed = jwtService.parse(header.substring(PREFIX.length()).trim());
            if (parsed.isPresent()) {
                Optional<Admin> admin = adminRepository.findById(parsed.get().id()).filter(Admin::isEnabled);
                if (admin.isPresent()) {
                    Admin a = admin.get();
                    if (a.isMustChangePassword() && !request.getRequestURI().startsWith("/api/auth/")) {
                        errorWriter.write(request, response, HttpStatus.FORBIDDEN, "PASSWORD_CHANGE_REQUIRED",
                                "You must change your password before continuing.");
                        return;
                    }
                    AdminPrincipal principal = new AdminPrincipal(a.getId(), a.getUsername(), a.getRole());
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(principal, null, authorities(a.getRole()));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
        }
        chain.doFilter(request, response);
    }

    static List<GrantedAuthority> authorities(AdminRole role) {
        if (role == AdminRole.SUPER_ADMIN) {
            return List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"), new SimpleGrantedAuthority("ROLE_ADMIN"));
        }
        return List.of(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }
}
