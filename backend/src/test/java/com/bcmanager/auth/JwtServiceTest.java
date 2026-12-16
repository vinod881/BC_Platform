package com.bcmanager.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bcmanager.admin.Admin;
import com.bcmanager.admin.AdminRole;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-unit-test-secret-123456";

    private static SecurityProperties props(String secret) {
        return new SecurityProperties(secret, Duration.ofMinutes(15), Duration.ofDays(7), false, 5,
                Duration.ofMinutes(15), "admin", "", List.of());
    }

    private static Admin admin() {
        Admin a = new Admin();
        ReflectionTestUtils.setField(a, "id", 7L);
        a.setUsername("akash");
        a.setRole(AdminRole.SUPER_ADMIN);
        return a;
    }

    @Test
    void roundTripsAToken() {
        Clock clock = Clock.fixed(Instant.now(), ZoneOffset.UTC);
        JwtService service = new JwtService(props(SECRET), clock);
        AdminPrincipal p = service.parse(service.createAccessToken(admin())).orElseThrow();
        assertEquals(7L, p.id());
        assertEquals("akash", p.username());
        assertEquals(AdminRole.SUPER_ADMIN, p.role());
    }

    @Test
    void rejectsTamperedAndExpiredTokens() {
        JwtService service = new JwtService(props(SECRET), Clock.systemUTC());
        String token = service.createAccessToken(admin());
        assertTrue(service.parse(token + "x").isEmpty());
        assertTrue(service.parse("garbage").isEmpty());
        JwtService past = new JwtService(props(SECRET), Clock.fixed(Instant.now().minus(Duration.ofHours(2)), ZoneOffset.UTC));
        assertTrue(service.parse(past.createAccessToken(admin())).isEmpty());
        JwtService other = new JwtService(props("another-secret-another-secret-123456789"), Clock.systemUTC());
        assertTrue(other.parse(token).isEmpty());
    }

    @Test
    void refusesWeakSecret() {
        assertThrows(IllegalStateException.class, () -> new JwtService(props("short"), Clock.systemUTC()));
        assertThrows(IllegalStateException.class, () -> new JwtService(props(null), Clock.systemUTC()));
    }
}
