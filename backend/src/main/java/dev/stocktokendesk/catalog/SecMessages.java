package dev.stocktokendesk.catalog;

import java.util.List;

final class SecMessages {
    static final String INVALID_COMPANY_IDENTIFIER = "Invalid SEC company identifier";
    static final String INVALID_FILING_IDENTIFIER = "Invalid SEC filing identifier";
    static final String INVALID_FILING_COLUMNS = "Invalid SEC filing columns";
    static final String COMPANY_FACTS_INVALID_SHAPE = "SEC Company Facts response has an invalid shape";
    static final String COMPANY_FACTS_INVALID_JSON = "SEC Company Facts response is not valid JSON";
    static final String COMPANY_TICKER_REFERENCE_INVALID_SHAPE =
            "SEC company ticker reference must be a JSON object";
    static final String COMPANY_TICKER_REFERENCE_INVALID_JSON =
            "SEC company ticker reference is not valid JSON";
    static final String MUTUAL_FUND_REFERENCE_INVALID_JSON = "SEC mutual fund reference is not valid JSON";
    static final String IDENTITY_MISMATCH = "SEC identity mismatch";
    static final String INVALID_SUBMISSION = "invalid submission";
    static final String INVALID_EXCHANGE_DIRECTORY = "Invalid SEC exchange directory";

    static String incompleteSnapshotSync(List<String> failed) {
        return "Incomplete SEC snapshot sync: " + failed;
    }

    static String mutualFundReferenceMissingField(String field) {
        return "SEC mutual fund reference must contain a " + field + " array";
    }

    static String invalidStoredReports(String cik) {
        return "Invalid stored SEC reports for " + cik;
    }

    private SecMessages() {
    }
}
