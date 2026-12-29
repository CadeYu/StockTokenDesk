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

class SecurityFundIdentitySyncPersistenceTest {
    @Test
    void persistsExactFundIdentitiesAndRemainsIdempotent() throws Exception {
        MysqlDataSource server = database();
        String schema = "f167a3_test_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = server.getConnection(); Statement ddl = admin.createStatement()) {
            ddl.execute("CREATE DATABASE " + schema);
            try {
                MysqlDataSource target = database(schema);
                Flyway.configure().dataSource(target).load().migrate();
                SqlSessionFactory factory = MapperSessions.factory(target);
                CatalogService catalog = new CatalogService(new CatalogDao(factory));
                SqlSessionTemplate sessions = new SqlSessionTemplate(factory);
                CompanyProfileCandidateMapper candidateMapper = sessions.getMapper(CompanyProfileCandidateMapper.class);
                SecurityFundIdentityMapper mapper = sessions.getMapper(SecurityFundIdentityMapper.class);
                RhjSnapshot.Token vti = new RhjSnapshot.Token(4663,
                        "0x1111111111111111111111111111111111111111",
                        "0x0000000000000000000000000000000000000001",
                        "VTI", "Vanguard Total Stock Market ETF Stock Token");
                RhjSnapshot.Token aapl = new RhjSnapshot.Token(4663,
                        "0x2222222222222222222222222222222222222222",
                        "0x0000000000000000000000000000000000000002",
                        "AAPL", "Apple Stock Token");
                catalog.publish(new RhjSnapshot(LocalDate.of(2026, 12, 22), List.of(vti, aapl)));
                candidateMapper.upsert(new CompanyProfileCandidate(4663,
                        vti.contractAddress(), "VTI", vti.tokenName(),
                        CompanyProfileCandidate.CandidateStatus.REVIEW_REQUIRED, null, null,
                        "SEC_COMPANY_TICKERS", "https://www.sec.gov/files/company_tickers.json",
                        Instant.parse("2026-12-22T00:00:00Z"), "ETF-like asset requires manual mapping."));
                candidateMapper.upsert(new CompanyProfileCandidate(4663,
                        aapl.contractAddress(), "AAPL", aapl.tokenName(),
                        CompanyProfileCandidate.CandidateStatus.VERIFIED, "0000320193", "Apple Inc.",
                        "SEC_COMPANY_TICKERS", "https://www.sec.gov/files/company_tickers.json",
                        Instant.parse("2026-12-22T00:00:00Z"), "Exact ticker match."));

                SecMutualFundReferenceClient referenceClient = () -> List.of(
                        new SecMutualFundReference("0000036405", "S000002848", "C000007808", "VTI"));
                SecurityFundIdentitySyncService service = new SecurityFundIdentitySyncService(
                        catalog, candidateMapper, mapper, referenceClient,
                        new org.springframework.transaction.support.TransactionTemplate(
                                new org.springframework.jdbc.datasource.DataSourceTransactionManager(target)),
                        Clock.fixed(Instant.parse("2026-12-22T01:02:03Z"), ZoneOffset.UTC));

                SecurityFundIdentitySyncReport first = service.sync();
                SecurityFundIdentitySyncReport second = service.sync();

                assertEquals(new SecurityFundIdentitySyncReport(1, 1, 0, 0), first);
                assertEquals(first, second);
                List<SecurityFundIdentityMapper.Row> rows = mapper.findAll();
                assertEquals(1, rows.size());
                SecurityFundIdentityMapper.Row row = rows.getFirst();
                assertEquals("VTI", row.ticker());
                assertEquals("0000036405", row.registrantCik());
                assertEquals("S000002848", row.seriesId());
                assertEquals("C000007808", row.classId());
                assertEquals(SecurityFundIdentity.QualityStatus.REVIEW_REQUIRED, row.qualityStatus());
                assertTrue(row.reason().contains("manual security review"));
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
