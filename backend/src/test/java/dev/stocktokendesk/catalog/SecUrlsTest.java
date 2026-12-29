package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class SecUrlsTest {
    @Test
    void companyDocumentsKeepCikPaddingAndUseOnePathSeparator() {
        assertEquals("https://data.sec.gov/submissions/CIK0000320193.json", SecUrls.submissions("0000320193"));
        assertEquals("https://sec.test/facts/CIK0000320193.json",
                SecUrls.companyDocument("https://sec.test/facts/", "0000320193"));
        assertThrows(IllegalArgumentException.class, () -> SecUrls.submissions("320193"));
    }

    @Test
    void filingDirectoryUsesIssuerReferenceAndTheFullAccessionForItsFileName() {
        String accession = "0001628280-26-068253";
        assertEquals("https://www.sec.gov/Archives/edgar/data/1315098/000162828026068253/0001628280-26-068253-index.html",
                SecUrls.filingIndex("1315098", accession));
        assertThrows(IllegalArgumentException.class, () -> SecUrls.filingIndex("0001315098", accession));
        assertThrows(IllegalArgumentException.class, () -> SecUrls.filingIndex("1315098", "bad"));
    }
}
