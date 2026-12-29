package dev.stocktokendesk.catalog;

import java.util.HashMap;
import java.util.Map;

enum SecFilingForm {
    QUARTERLY("10-Q", Category.PERIODIC),
    ANNUAL("10-K", Category.PERIODIC),
    FOREIGN_ANNUAL("20-F", Category.PERIODIC),
    CANADIAN_ANNUAL("40-F", Category.PERIODIC),
    CURRENT("8-K", Category.CURRENT),
    FOREIGN_CURRENT("6-K", Category.CURRENT);

    enum Category { PERIODIC, CURRENT }

    private static final String AMENDMENT = "/A";
    private static final Map<String, SecFilingForm> BY_CODE = lookup();

    private static Map<String, SecFilingForm> lookup() {
        Map<String, SecFilingForm> result = new HashMap<>();
        for (SecFilingForm form : values()) result.put(form.code, form);
        return Map.copyOf(result);
    }

    private final String code;
    private final Category category;

    SecFilingForm(String code, Category category) {
        this.code = code;
        this.category = category;
    }

    String code() {
        return code;
    }

    Category category() {
        return category;
    }

    static SecFilingForm forReport(String code) {
        String base = code.endsWith(AMENDMENT) ? code.substring(0, code.length() - AMENDMENT.length()) : code;
        return BY_CODE.get(base);
    }

    // Only foreign annual amendments are currently eligible for Company Facts.
    static SecFilingForm forFacts(String code) {
        if (code.equals(FOREIGN_ANNUAL.code + AMENDMENT)) return FOREIGN_ANNUAL;
        SecFilingForm form = BY_CODE.get(code);
        return form == QUARTERLY || form == ANNUAL || form == FOREIGN_ANNUAL ? form : null;
    }
}
