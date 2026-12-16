package com.bcmanager.common.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Single source of "now" for the whole application. Business dates (BC day, due day, "today")
 * are always evaluated in the office time zone, never in the server's default zone.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock(@Value("${app.business-zone}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }
}
