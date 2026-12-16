package com.bcmanager.auth;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bcmanager.admin.Admin;
import com.bcmanager.admin.AdminRole;
import com.bcmanager.admin.AdminController;
import com.bcmanager.admin.AdminRepository;
import com.bcmanager.admin.AdminService;
import com.bcmanager.dashboard.DashboardController;
import com.bcmanager.dashboard.DashboardService;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {DashboardController.class, AdminController.class})
@Import({SecurityConfig.class, RestErrorWriter.class, RestAuthEntryPoint.class, RestAccessDeniedHandler.class,
        JwtService.class, SecurityRulesTest.Config.class})
class SecurityRulesTest {

    @TestConfiguration
    @EnableConfigurationProperties(SecurityProperties.class)
    static class Config {
        @Bean
        Clock clock() {
            return Clock.systemUTC();
        }
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    JwtService jwtService;
    @MockitoBean
    AdminRepository adminRepository;
    @MockitoBean
    DashboardService dashboardService;
    @MockitoBean
    AdminService adminService;

    private String tokenFor(long id, AdminRole role, boolean mustChange) {
        Admin a = new Admin();
        ReflectionTestUtils.setField(a, "id", id);
        a.setUsername("user" + id);
        a.setRole(role);
        a.setEnabled(true);
        a.setMustChangePassword(mustChange);
        when(adminRepository.findById(id)).thenReturn(Optional.of(a));
        return "Bearer " + jwtService.createAccessToken(a);
    }

    @Test
    void anonymousIsRejectedWithJson401() throws Exception {
        mvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").exists());
    }

    @Test
    void garbageTokenIsRejected() throws Exception {
        mvc.perform(get("/api/dashboard").header("Authorization", "Bearer nonsense"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void passwordChangeIsEnforcedBeforeAnythingElse() throws Exception {
        mvc.perform(get("/api/dashboard").header("Authorization", tokenFor(1, AdminRole.ADMIN, true)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
    }

    @Test
    void plainAdminCannotManageAdmins() throws Exception {
        mvc.perform(get("/api/admins").header("Authorization", tokenFor(2, AdminRole.ADMIN, false)))
                .andExpect(status().isForbidden());
    }

    @Test
    void unknownPathsAreDenied() throws Exception {
        mvc.perform(get("/something-else")).andExpect(status().is4xxClientError());
    }
}
