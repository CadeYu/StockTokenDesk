package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

class SecFilingFormTest {
    @Test
    void reportAmendmentsKeepTheirCategoryWithoutExpandingFactEligibility() {
        for (String code : List.of("10-Q/A", "10-K/A", "40-F", "40-F/A")) {
            assertEquals(SecFilingForm.Category.PERIODIC, SecFilingForm.forReport(code).category());
            assertNull(SecFilingForm.forFacts(code));
        }
        for (String code : List.of("8-K", "8-K/A", "6-K", "6-K/A")) {
            assertEquals(SecFilingForm.Category.CURRENT, SecFilingForm.forReport(code).category());
            assertNull(SecFilingForm.forFacts(code));
        }
        assertEquals(SecFilingForm.FOREIGN_ANNUAL, SecFilingForm.forFacts("20-F/A"));
        assertNull(SecFilingForm.forReport("20-F/A/A"));
        assertNull(SecFilingForm.forReport("4"));
    }
}
