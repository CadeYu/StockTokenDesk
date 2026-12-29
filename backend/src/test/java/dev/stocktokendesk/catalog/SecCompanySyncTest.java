package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class SecCompanySyncTest {
    private static final SecCompanyMapper.Target AEHR = new SecCompanyMapper.Target("0001040470", "AEHR");
    private static final Instant NOW = Instant.parse("2026-12-24T00:00:00Z");

    private ObjectNode sample() throws IOException {
        return (ObjectNode) new ObjectMapper().readTree("""
                {"cik":"0001040470","tickers":["OTHER","AEHR"],"exchanges":["NYSE","Nasdaq"],
                 "sic":"3825","sicDescription":"Testing","website":"javascript:alert(1)",
                 "filings":{"recent":{
                  "form":["10-K","4","8-K","10-Q/A"],
                  "accessionNumber":["0001040470-26-000001","ignored","0001040470-26-000002","0001040470-26-000003"],
                  "reportDate":["2026-05-31","","","2026-09-25"],
                  "filingDate":["2026-07-01","2026-12-02","2026-12-01","2026-11-06"],
                  "acceptanceDateTime":["2026-07-01T01:00:00Z","2026-12-02T02:00:00Z","2026-12-01T13:00:00Z","2026-11-06T22:00:00Z"]}}}
                """);
    }

    @Test
    void retainsLatestPeriodicAndCurrentReportsWithoutInsiderFilings() throws Exception {
        SecCompanySnapshot data = SecCompanySnapshot.from(SecCompanySync.parse(AEHR, "Nasdaq", sample(), NOW));
        assertEquals("Manufacturing", data.sector());
        assertNull(data.website());
        assertEquals(2, data.reports().size());
        assertEquals("8-K", data.reports().getFirst().form());
        assertNull(data.reports().getFirst().periodEnd());
        assertEquals("10-Q/A", data.reports().getLast().form());
        assertEquals("https://www.sec.gov/Archives/edgar/data/1040470/000104047026000003/0001040470-26-000003-index.html",
                data.reports().getLast().sourceUrl());
        assertEquals(AssetHomepageContext.Status.VERIFIED, AssetHomepageService.filingStatus(data, null, NOW).status());
        assertEquals(AssetHomepageContext.Status.STALE,
                AssetHomepageService.filingStatus(data, null, Instant.parse("2026-12-26T00:00:00Z")).status());
    }

    @Test
    void rejectsMalformedIdentifiersButKeepsReportsWhenIndustryIsUnknown() throws Exception {
        SecCompanyMapper.Target shortCik = new SecCompanyMapper.Target("1040470", "AEHR");
        assertThrows(IOException.class, () -> SecCompanySync.parse(shortCik, "Nasdaq",
                sample().put("cik", shortCik.cik()), NOW));
        ObjectNode invalidReport = sample();
        invalidReport.withArray("/filings/recent/accessionNumber").set(0, "0001040470-26-1");
        assertThrows(IOException.class, () -> SecCompanySync.parse(AEHR, "Nasdaq", invalidReport, NOW));
        SecCompanySnapshot data = SecCompanySnapshot.from(
                SecCompanySync.parse(AEHR, "Nasdaq", sample().put("sic", "382"), NOW));
        assertNull(data.sic());
        assertNull(data.sector());
        assertEquals(2, data.reports().size());
    }

    @Test
    void rejectsCrossListedMismatchWrongIssuerAndTruncatedColumns() throws Exception {
        assertThrows(IOException.class, () -> SecCompanySync.parse(AEHR, "NYSE", sample(), NOW));
        assertThrows(IOException.class, () -> SecCompanySync.parse(AEHR, "Nasdaq", sample().put("cik", "0000000001"), NOW));
        ObjectNode broken = sample();
        ((ObjectNode) broken.at("/filings/recent")).putArray("filingDate");
        assertThrows(IOException.class, () -> SecCompanySync.parse(AEHR, "Nasdaq", broken, NOW));
    }
}
