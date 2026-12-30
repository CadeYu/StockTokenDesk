package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.mysql.cj.jdbc.MysqlDataSource;
import dev.stocktokendesk.storage.MapperSessions;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionTemplate;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

class CompanyProfilePersistenceTest {
    @Test
    void readsCuratedProfileByTokenIdentityAndReturnsUnavailableForMissingProfile() throws Exception {
        MysqlDataSource server = database();
        String schema = "f154_test_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = server.getConnection(); Statement ddl = admin.createStatement()) {
            ddl.execute("CREATE DATABASE " + schema);
            try {
                MysqlDataSource target = database(schema);
                Flyway.configure().dataSource(target).load().migrate();
                SqlSessionFactory factory = MapperSessions.factory(target);
                CatalogService catalog = new CatalogService(new CatalogDao(factory));
                CompanyProfileMapper mapper = sessionMapper(factory);
                CompanyProfileService service = new CompanyProfileService(catalog, mapper);
                RhjSnapshot.Token aapl = new RhjSnapshot.Token(4663,
                        "0xaf3d76f1834a1d425780943c99ea8a608f8a93f9",
                        "0x00000000000000000000000000000000c2425be3658540dd8e2424cbf3c5c649",
                        "AAPL", "Apple Stock Token");
                RhjSnapshot.Token unknown = new RhjSnapshot.Token(4663,
                        "0x1111111111111111111111111111111111111111",
                        "0x0000000000000000000000000000000000000000000000000000000000000001",
                        "UNKNOWN", "Unknown Stock Token");
                catalog.publish(new RhjSnapshot(LocalDate.of(2026, 12, 21), List.of(aapl, unknown)));

                CompanyProfileObservation stored = service.find(4663, aapl.contractAddress());
                CompanyProfileObservation unavailable = service.find(4663, unknown.contractAddress());

                assertEquals("Apple", stored.displayName());
                assertEquals("Apple Inc.", stored.legalName());
                assertEquals("NASDAQ", stored.exchange());
                assertEquals("PROJECT_CURATED", stored.source());
                assertEquals(CompanyProfileObservation.QualityStatus.CURATED, stored.qualityStatus());
                assertEquals(CompanyProfileObservation.QualityStatus.UNAVAILABLE, unavailable.qualityStatus());
                assertNull(unavailable.displayName());
                assertNull(unavailable.source());

                SecCompanyMapper snapshots = new SqlSessionTemplate(factory).getMapper(SecCompanyMapper.class);
                assertEquals(List.of(new SecCompanyMapper.Target("0000320193", "AAPL")), snapshots.targets());
                java.time.Instant now = java.time.Instant.parse("2026-12-24T00:00:00Z");
                SecCompanyMapper.Row snapshot = new SecCompanyMapper.Row("0000320193", "AAPL", "Nasdaq",
                        "3571", "Electronic Computers", null, "[]", now);
                snapshots.save(snapshot);
                snapshots.save(snapshot);
                snapshots.save(new SecCompanyMapper.Row("0000320193", "AAPL", "Old", null, null, null, "[]", now.minusSeconds(1)));
                assertEquals(snapshot, snapshots.find("0000320193", "AAPL"));
                assertNull(snapshots.find("0000000001", "AAPL"));
            } finally {
                ddl.execute("DROP DATABASE " + schema);
            }
        }
    }

    private static CompanyProfileMapper sessionMapper(SqlSessionFactory factory) {
        return new SqlSessionTemplate(factory).getMapper(CompanyProfileMapper.class);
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
