package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mysql.cj.jdbc.MysqlDataSource;
import dev.stocktokendesk.storage.MapperSessions;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.session.SqlSessionFactory;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;

class CompanyProfileCandidateSyncPersistenceTest {
    @Test
    void discoversExactAndMissingTickersAndUpsertsIdempotently() throws Exception {
        MysqlDataSource server = database();
        String schema = "f167a_test_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = server.getConnection(); Statement ddl = admin.createStatement()) {
            ddl.execute("CREATE DATABASE " + schema);
            try {
                MysqlDataSource target = database(schema);
                Flyway.configure().dataSource(target).load().migrate();
                SqlSessionFactory factory = MapperSessions.factory(target);
                CatalogService catalog = new CatalogService(new CatalogDao(factory));
                CompanyProfileCandidateMapper mapper = new SqlSessionTemplate(factory)
                        .getMapper(CompanyProfileCandidateMapper.class);
                RhjSnapshot.Token aapl = new RhjSnapshot.Token(4663,
                        "0xaf3d76f1834a1d425780943c99ea8a608f8a93f9",
                        "0x00000000000000000000000000000000c2425be3658540dd8e2424cbf3c5c649",
                        "AAPL", "Apple Stock Token");
                RhjSnapshot.Token etf = new RhjSnapshot.Token(4663,
                        "0x1111111111111111111111111111111111111111",
                        "0x0000000000000000000000000000000000000000000000000000000000000001",
                        "SPY", "SPY Stock Token");
                catalog.publish(new RhjSnapshot(LocalDate.of(2026, 12, 22), List.of(etf, aapl)));

                SecCompanyTickerReferenceClient referenceClient = () -> List.of(
                        new SecCompanyTickerReference("0000320193", "AAPL", "Apple Inc."));
                CompanyProfileCandidateSyncService service = new CompanyProfileCandidateSyncService(
                        catalog, mapper, referenceClient,
                        Clock.fixed(Instant.parse("2026-12-22T01:02:03Z"), ZoneOffset.UTC));

                CompanyProfileCandidateSyncReport first = service.sync();
                CompanyProfileCandidateSyncReport second = service.sync();

                assertEquals(new CompanyProfileCandidateSyncReport(2, 1, 1, 0), first);
                assertEquals(first, second);
                List<CompanyProfileCandidateMapper.Row> rows = mapper.findAll();
                assertEquals(2, rows.size());
                CompanyProfileCandidateMapper.Row aaplRow = null;
                CompanyProfileCandidateMapper.Row etfRow = null;
                for (CompanyProfileCandidateMapper.Row row : rows) {
                    if (row.ticker().equals("AAPL")) aaplRow = row;
                    if (row.ticker().equals("SPY")) etfRow = row;
                }
                if (aaplRow == null || etfRow == null) throw new AssertionError("Expected AAPL and SPY rows");
                assertEquals(CompanyProfileCandidate.CandidateStatus.VERIFIED, aaplRow.candidateStatus());
                assertEquals("0000320193", aaplRow.cik());
                assertEquals("Apple Inc.", aaplRow.legalName());
                assertTrue(aaplRow.reason().contains("still need enrichment"));
                assertEquals(CompanyProfileCandidate.CandidateStatus.REVIEW_REQUIRED, etfRow.candidateStatus());
                assertTrue(etfRow.reason().contains("absent from SEC company_tickers.json"));
                assertTrue(etfRow.reason().contains("ETF-like"));
            } finally {
                ddl.execute("DROP DATABASE " + schema);
            }
        }
    }

    private static MysqlDataSource database() {
        MysqlDataSource db = new MysqlDataSource();
        db.setURL(System.getenv().getOrDefault("CATALOG_TEST_SERVER_URL", "jdbc:mysql://127.0.0.1:3306/"));
        db.setUser(System.getenv().getOrDefault("CATALOG_TEST_USER", "root"));
        db.setPassword(System.getenv().getOrDefault("CATALOG_TEST_PASSWORD", ""));
        return db;
    }

    private static MysqlDataSource database(String schema) {
        MysqlDataSource db = database();
        db.setURL(database().getUrl() + schema);
        return db;
    }
}
