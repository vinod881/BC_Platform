package com.bcmanager.dashboard;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DashboardReceiverMatchTest {

    @Test
    void matchesByUsernameOrFullNameIgnoringCase() {
        assertThat(DashboardService.matchesReceiver("ajay", "Someone", "Ajay")).isTrue();
        assertThat(DashboardService.matchesReceiver("admin2", "  AKASH Kumar", "Akash")).isTrue();
    }

    @Test
    void doesNotMatchOtherNames() {
        assertThat(DashboardService.matchesReceiver("admin", "Office Admin", "Ajay")).isFalse();
        assertThat(DashboardService.matchesReceiver(null, null, "Akash")).isFalse();
    }
}
