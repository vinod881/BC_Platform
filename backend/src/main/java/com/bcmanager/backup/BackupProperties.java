package com.bcmanager.backup;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.backup")
public record BackupProperties(String directory, String dbHost, int dbPort, String dbName, String dbUser,
                               String dbPassword, String cron) {
}
