package com.bcmanager.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class PlaceholderRendererTest {

    @Test
    void replacesKnownPlaceholdersAndKeepsUnknownOnes() {
        String out = PlaceholderRenderer.render("Hi {MemberName}, pay {Amount} for {BCName} {Nope}",
                Map.of("MemberName", "Ravi", "Amount", "6500", "BCName", "Office BC"));
        assertThat(out).isEqualTo("Hi Ravi, pay 6500 for Office BC {Nope}");
    }

    @Test
    void valuesWithDollarSignsAndBackslashesAreInsertedLiterally() {
        assertThat(PlaceholderRenderer.render("{MemberName}", Map.of("MemberName", "A$1\\B"))).isEqualTo("A$1\\B");
    }

    @Test
    void findsPlaceholdersThatAreNotAllowed() {
        assertThat(PlaceholderRenderer.unknown("{MemberName} {Bogus} {Other}")).containsExactly("Bogus", "Other");
        assertThat(PlaceholderRenderer.unknown("{MemberName} {FineAmount} {TotalDue}")).isEmpty();
    }

    @Test
    void everyStoredTemplateCodeIsKnown() {
        assertThat(TemplateCodes.ALL).containsKeys("BC_REMINDER", "BC_DAY", "WINNER", "DUE_REMINDER", "FINAL_REMINDER",
                "MONTHLY_REPORT", "GREETING_DIWALI", "GREETING_BIRTHDAY");
    }
}
