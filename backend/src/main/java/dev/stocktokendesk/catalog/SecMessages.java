package dev.stocktokendesk.catalog;

final class SecMessages {
    static final String INVALID_COMPANY_IDENTIFIER = "Invalid SEC company identifier";
    static final String INVALID_FILING_IDENTIFIER = "Invalid SEC filing identifier";
    static final String INVALID_FILING_COLUMNS = "Invalid SEC filing columns";

    static String invalidStoredReports(String cik) {
        return "Invalid stored SEC reports for " + cik;
    }

    private SecMessages() {
    }
}
