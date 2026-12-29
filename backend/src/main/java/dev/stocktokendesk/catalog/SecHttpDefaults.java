package dev.stocktokendesk.catalog;

import java.time.Duration;

final class SecHttpDefaults {
    static final Duration STANDARD_CONNECT_TIMEOUT = Duration.ofSeconds(5);
    static final Duration STANDARD_REQUEST_TIMEOUT = Duration.ofSeconds(15);
    static final int STANDARD_MAX_RESPONSE_BYTES = 16 * 1024 * 1024;
    static final Duration REFERENCE_DIRECTORY_REQUEST_TIMEOUT = Duration.ofSeconds(30);
    static final int LARGE_RESPONSE_BYTES = 32 * 1024 * 1024;
    static final String USER_AGENT = "StockTokenDesk/0.1 (local development)";
    static final String COMPANY_TICKERS_URL = "https://www.sec.gov/files/company_tickers.json";
    static final String MUTUAL_FUNDS_URL = "https://www.sec.gov/files/company_tickers_mf.json";
    static final String COMPANY_FACTS_BASE_URL = "https://data.sec.gov/api/xbrl/companyfacts";
    static final String EXCHANGE_DIRECTORY_URL = "https://www.sec.gov/files/company_tickers_exchange.json";
    static final String SUBMISSIONS_BASE_URL = "https://data.sec.gov/submissions";
    static final String CIK_PATH_PREFIX = "/CIK";
    static final String JSON_PATH_SUFFIX = ".json";

    private SecHttpDefaults() {
    }
}
