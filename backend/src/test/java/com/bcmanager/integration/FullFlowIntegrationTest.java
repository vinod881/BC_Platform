package com.bcmanager.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Runs the real application against a real MySQL (needs Docker): login, forced password change, a BC from start to winner. */
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FullFlowIntegrationTest {

    @Container
    @ServiceConnection
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4");

    private static final String NEW_PASSWORD = "Changed#Pass2026";
    private static String token;

    @Autowired
    TestRestTemplate rest;

    private HttpEntity<Object> auth(Object body) {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            h.setBearerAuth(token);
        }
        return new HttpEntity<>(body, h);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> login(String password) {
        ResponseEntity<Map> r = rest.postForEntity("/api/auth/login", auth(Map.of("username", "admin", "password", password)), Map.class);
        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.OK);
        return r.getBody();
    }

    @Test
    @Order(1)
    void wrongPasswordIsRejectedAndProtectedEndpointsNeedLogin() {
        ResponseEntity<Map> bad = rest.postForEntity("/api/auth/login", auth(Map.of("username", "admin", "password", "wrong")), Map.class);
        assertThat(bad.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        ResponseEntity<String> anon = rest.getForEntity("/api/groups", String.class);
        assertThat(anon.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @Order(2)
    void firstLoginForcesPasswordChange() {
        token = (String) login("Bootstrap#Pass123").get("accessToken");
        ResponseEntity<Map> blocked = rest.exchange("/api/groups", HttpMethod.GET, auth(null), Map.class);
        assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        ResponseEntity<Void> changed = rest.exchange("/api/auth/change-password", HttpMethod.POST,
                auth(Map.of("currentPassword", "Bootstrap#Pass123", "newPassword", NEW_PASSWORD)), Void.class);
        assertThat(changed.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        token = (String) login(NEW_PASSWORD).get("accessToken");
    }

    @Test
    @Order(3)
    @SuppressWarnings("unchecked")
    void groupMemberPaymentAndWinnerFlow() {
        Map<String, Object> group = Map.of("name", "Test BC", "monthlyAmount", 1000, "seats", 2, "durationMonths", 2,
                "startMonth", YearMonth.now().toString(), "bcDay", 5, "dueDay", 15);
        ResponseEntity<Map> created = rest.exchange("/api/groups", HttpMethod.POST, auth(group), Map.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Number groupId = (Number) created.getBody().get("id");

        for (String name : List.of("Alpha", "Beta")) {
            ResponseEntity<Map> m = rest.exchange("/api/groups/" + groupId + "/members", HttpMethod.POST,
                    auth(Map.of("name", name, "phone", "9876543210")), Map.class);
            assertThat(m.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        }
        ResponseEntity<Map> badPhone = rest.exchange("/api/groups/" + groupId + "/members", HttpMethod.POST,
                auth(Map.of("name", "Gamma", "phone", "123")), Map.class);
        assertThat(badPhone.getStatusCode().is4xxClientError()).isTrue();

        ResponseEntity<List<Map<String, Object>>> months = rest.exchange("/api/groups/" + groupId + "/collections",
                HttpMethod.GET, auth(null), new ParameterizedTypeReference<>() { });
        assertThat(months.getBody()).isNotEmpty();
        Number collectionId = (Number) months.getBody().get(0).get("id");

        ResponseEntity<Map> payments = rest.exchange("/api/collections/" + collectionId + "/payments", HttpMethod.GET, auth(null), Map.class);
        List<Map<String, Object>> rows = (List<Map<String, Object>>) payments.getBody().get("content");
        assertThat(rows).hasSize(2);
        for (Map<String, Object> row : rows) {
            ResponseEntity<Map> paid = rest.exchange("/api/payments/" + row.get("id"), HttpMethod.PUT,
                    auth(Map.of("status", "PAID")), Map.class);
            assertThat(paid.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat((String) paid.getBody().get("receiptNo")).startsWith("RC-");
        }

        Number memberId = (Number) rows.get(0).get("memberId");
        ResponseEntity<Map> winner = rest.exchange("/api/collections/" + collectionId + "/winner", HttpMethod.POST,
                auth(Map.of("memberId", memberId)), Map.class);
        assertThat(winner.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(((Number) winner.getBody().get("payoutAmount")).intValue()).isEqualTo(2000);

        ResponseEntity<Map> second = rest.exchange("/api/collections/" + collectionId + "/winner", HttpMethod.POST,
                auth(Map.of("memberId", rows.get(1).get("memberId"))), Map.class);
        assertThat(second.getStatusCode().is4xxClientError()).isTrue();

        ResponseEntity<byte[]> pdf = rest.exchange("/api/reports/groups/" + groupId + "/winners?format=PDF", HttpMethod.GET, auth(null), byte[].class);
        assertThat(pdf.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(new String(pdf.getBody(), 0, 4)).isEqualTo("%PDF");

        ResponseEntity<Map> dash = rest.exchange("/api/dashboard", HttpMethod.GET, auth(null), Map.class);
        assertThat(dash.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}
