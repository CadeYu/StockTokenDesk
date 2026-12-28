package dev.stocktokendesk.catalog;

final class SecHttpDefaults {
    static final String USER_AGENT = "StockTokenDesk/0.1 (local development)";
    static final String EXCHANGE_DIRECTORY_URL = "https://www.sec.gov/files/company_tickers_exchange.json";
    static final String SUBMISSIONS_BASE_URL = "https://data.sec.gov/submissions";

    private SecHttpDefaults() {
    }
}
