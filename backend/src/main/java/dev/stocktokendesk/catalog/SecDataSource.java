package dev.stocktokendesk.catalog;

public enum SecDataSource {
    COMPANY_TICKERS("SEC_COMPANY_TICKERS"),
    COMPANY_TICKERS_MF("SEC_COMPANY_TICKERS_MF"),
    COMPANY_FACTS("SEC_COMPANY_FACTS"),
    COMPANY_FACTS_MAPPING("SEC_COMPANY_FACTS_MAPPING"),
    SUBMISSIONS("SEC_SUBMISSIONS");

    private final String key;

    SecDataSource(String key) {
        this.key = key;
    }

    public String key() {
        return key;
    }
}
