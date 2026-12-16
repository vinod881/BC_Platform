package com.bcmanager.exports;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Where the monthly Excel files are kept. Relative paths are resolved from the folder the backend is started in. */
@ConfigurationProperties(prefix = "app.exports")
public record ExportProperties(String directory) {
}
