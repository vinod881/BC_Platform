package com.bcmanager.exports;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MonthExportNamingTest {

    @Test
    void slugKeepsLettersAndDigitsOnly() {
        assertThat(MonthExportService.slug("Office BC #1 (50,000)")).isEqualTo("office-bc-1-50-000");
    }

    @Test
    void emptyNameFallsBack() {
        assertThat(MonthExportService.slug("   ")).isEqualTo("bc");
        assertThat(MonthExportService.slug(null)).isEqualTo("bc");
    }

    @Test
    void longNamesAreTrimmedWithoutTrailingDash() {
        String slug = MonthExportService.slug("a".repeat(39) + " bbbbbbbbbb");
        assertThat(slug.length()).isLessThanOrEqualTo(40);
        assertThat(slug).doesNotEndWith("-");
    }
}
