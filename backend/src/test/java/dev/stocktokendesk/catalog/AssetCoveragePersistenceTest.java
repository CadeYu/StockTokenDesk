package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.mysql.cj.jdbc.MysqlDataSource;
import dev.stocktokendesk.storage.MapperSessions;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.session.SqlSessionFactory;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class AssetCoveragePersistenceTest {
    @Test
    void countsOnlyTheLatestSnapshotAndSeparatesFallbackFromVerifiedCoverage() throws Exception {
        MysqlDataSource server = database();
        String schema = "f156_test_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = server.getConnection(); Statement ddl = admin.createStatement()) {
            ddl.execute("CREATE DATABASE " + schema);
            try {
                MysqlDataSource target = database(schema);
                Flyway.configure().dataSource(target).load().migrate();
                SqlSessionFactory factory = MapperSessions.factory(target);
                CatalogService catalog = new CatalogService(new CatalogDao(factory));
                AssetCoverageMapper mapper = new org.mybatis.spring.SqlSessionTemplate(factory)
                        .getMapper(AssetCoverageMapper.class);
                AssetCoverageService coverageService = new AssetCoverageService(mapper);
                ResponseStatusException unavailable = assertThrows(ResponseStatusException.class,
                        coverageService::latestSnapshot);
                assertEquals(503, unavailable.getStatusCode().value());

                RhjSnapshot.Token old = token("0x1111111111111111111111111111111111111111", "OLD");
                RhjSnapshot.Token aapl = token("0xaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa1", "AAPL");
                RhjSnapshot.Token rblx = token("0xbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb2", "RBLX");
                catalog.publish(new RhjSnapshot(LocalDate.of(2026, 12, 20), List.of(old)));
                catalog.publish(new RhjSnapshot(LocalDate.of(2026, 12, 21), List.of(aapl, rblx)));
                insertPresentation(target, aapl.contractAddress());
                insertCompanyProfile(target, aapl.contractAddress(), "CURATED");
                insertCompanyProfile(target, rblx.contractAddress(), "CURATED");
                insertFinancialMetric(target, rblx.contractAddress());
                insertPresentation(target, old.contractAddress());
                insertFinancialMetric(target, old.contractAddress());

                AssetCoverageSummary summary = coverageService.latestSnapshot();

                assertEquals(2L, summary.totalTokens());
                assertEquals(1L, summary.themedAssets());
                assertEquals(2L, summary.curatedCompanyProfiles());
                assertEquals(1L, summary.verifiedFinancialMetricAssets());
                assertEquals(1L, summary.fallbackAssets());
            } finally {
                ddl.execute("DROP DATABASE " + schema);
            }
        }
    }

    private static RhjSnapshot.Token token(String address, String ticker) {
        return new RhjSnapshot.Token(4663, address,
                "0x0000000000000000000000000000000000000000000000000000000000000001",
                ticker, ticker + " Stock Token");
    }

    private static void insertPresentation(MysqlDataSource database, String address) throws Exception {
        String sql = "INSERT INTO asset_presentation "
                + "(chain_id, contract_address, ticker, company_name, exchange_name, sector, summary, motif, "
                + "logo_src, theme_json, filing_label, quality_status) "
                + "VALUES (4663, ?, 'TEST', 'Test Company', 'NASDAQ: TEST', 'Technology', 'Summary', "
                + "'TEST', NULL, JSON_OBJECT('id', 'test'), 'Not connected', 'VERIFIED')";
        try (Connection connection = database.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, address);
            statement.executeUpdate();
        }
    }

    private static void insertCompanyProfile(MysqlDataSource database, String address, String qualityStatus)
            throws Exception {
        String sql = "INSERT INTO company_profile_observation "
                + "(chain_id, contract_address, display_name, ticker, source_name, quality_status) "
                + "VALUES (4663, ?, 'Test Company', 'TEST', 'PROJECT_CURATED', ?)";
        try (Connection connection = database.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, address);
            statement.setString(2, qualityStatus);
            statement.executeUpdate();
        }
    }

    private static void insertFinancialMetric(MysqlDataSource database, String address) throws Exception {
        String sql = "INSERT INTO financial_metric_observation "
                + "(chain_id, contract_address, metric, value_decimal, unit, period_end, source_name, quality_status) "
                + "VALUES (4663, ?, 'REVENUE', '100', 'USD', '2026-09-30', 'TEST', 'VERIFIED')";
        try (Connection connection = database.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, address);
            statement.executeUpdate();
        }
    }

    private static MysqlDataSource database() {
        MysqlDataSource database = new MysqlDataSource();
        database.setURL(System.getenv().getOrDefault("CATALOG_TEST_SERVER_URL", "jdbc:mysql://127.0.0.1:3306/"));
        database.setUser(System.getenv().getOrDefault("CATALOG_TEST_USER", "root"));
        database.setPassword(System.getenv().getOrDefault("CATALOG_TEST_PASSWORD", ""));
        return database;
    }

    private static MysqlDataSource database(String schema) {
        MysqlDataSource database = database();
        database.setURL(database().getUrl() + schema);
        return database;
    }
}
