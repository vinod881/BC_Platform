package com.bcmanager.auth;

import com.bcmanager.admin.Admin;
import com.bcmanager.admin.AdminRepository;
import com.bcmanager.admin.AdminRole;
import java.security.SecureRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates the first super admin when the database has no admins. The password must be changed at first sign-in. */
@Component
public class BootstrapAdminRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminRunner.class);
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";

    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecurityProperties properties;

    public BootstrapAdminRunner(AdminRepository adminRepository, PasswordEncoder passwordEncoder,
                                SecurityProperties properties) {
        this.adminRepository = adminRepository;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (adminRepository.count() > 0) {
            return;
        }
        String password = properties.bootstrapPassword();
        boolean generated = password == null || password.isBlank();
        if (generated) {
            password = randomPassword();
        }
        String username = properties.bootstrapUsername().trim().toLowerCase();
        Admin admin = new Admin();
        admin.setUsername(username);
        admin.setFullName("Administrator");
        admin.setRole(AdminRole.SUPER_ADMIN);
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setEnabled(true);
        admin.setMustChangePassword(true);
        adminRepository.save(admin);
        if (generated) {
            log.warn("First admin created. Username: {}  Temporary password: {}  (shown once, change it at first sign-in)",
                    username, password);
        } else {
            log.info("First admin '{}' created from BOOTSTRAP_ADMIN_PASSWORD. It must be changed at first sign-in.", username);
        }
    }

    private static String randomPassword() {
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder("Aa1");
        for (int i = 0; i < 13; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
