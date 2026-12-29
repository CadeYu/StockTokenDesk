package dev.stocktokendesk.catalog;

public final class SecUrls {
    private static final String SUBMISSIONS_BASE = "https://data.sec.gov/submissions";
    private static final String CIK_DOCUMENT = "%s/CIK%s.json";
    private static final String FILING_INDEX = "https://www.sec.gov/Archives/edgar/data/%s/%s/%s-index.html";

    private SecUrls() {}

    static String submissions(String cik) {
        return companyDocument(SUBMISSIONS_BASE, cik);
    }

    static String companyDocument(String base, String cik) {
        if (!SecIdentifierFormat.isCik(cik)) throw new IllegalArgumentException(SecMessages.INVALID_COMPANY_IDENTIFIER);
        return CIK_DOCUMENT.formatted(base.replaceFirst("/$", ""), cik);
    }

    public static String filingIndex(String cikReference, String accession) {
        if (!SecIdentifierFormat.isCikReference(cikReference) || !SecIdentifierFormat.isAccessionNumber(accession)) {
            throw new IllegalArgumentException(SecMessages.INVALID_FILING_IDENTIFIER);
        }
        return FILING_INDEX.formatted(cikReference, accession.replace("-", ""), accession);
    }
}
