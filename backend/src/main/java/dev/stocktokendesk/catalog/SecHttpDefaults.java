package dev.stocktokendesk.catalog;

final class SecHttpDefaults {
    static final String USER_AGENT = "StockTokenDesk/0.1 (local development)";
    static final String COMPANY_TICKERS_URL = "https://www.sec.gov/files/company_tickers.json";
    static final String MUTUAL_FUNDS_URL = "https://www.sec.gov/files/company_tickers_mf.json";
    static final String COMPANY_FACTS_BASE_URL = "https://data.sec.gov/api/xbrl/companyfacts";
    static final String EXCHANGE_DIRECTORY_URL = "https://www.sec.gov/files/company_tickers_exchange.json";
    static final String SUBMISSIONS_BASE_URL = "https://data.sec.gov/submissions";

    private SecHttpDefaults() {
    }
}
