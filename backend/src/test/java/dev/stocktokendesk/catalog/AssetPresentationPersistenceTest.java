package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.mysql.cj.jdbc.MysqlDataSource;
import dev.stocktokendesk.storage.MapperSessions;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.mybatis.spring.SqlSessionTemplate;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

class AssetPresentationPersistenceTest {
    @Test
    void returnsStoredPresentationByTokenIdentityAndUsesFallbackForUnconfiguredToken() throws Exception {
        MysqlDataSource server = database();
        String schema = "f15_test_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = server.getConnection(); Statement ddl = admin.createStatement()) {
            ddl.execute("CREATE DATABASE " + schema);
            try {
                MysqlDataSource target = database(schema);
                Flyway.configure().dataSource(target).load().migrate();
                org.apache.ibatis.session.SqlSessionFactory factory = MapperSessions.factory(target);
                CatalogService catalog = new CatalogService(new CatalogDao(factory));
                AssetPresentationMapper mapper = new SqlSessionTemplate(factory).getMapper(AssetPresentationMapper.class);
                AssetPresentationService service = new AssetPresentationService(catalog, mapper);
                RhjSnapshot.Token aapl = new RhjSnapshot.Token(4663,
                        "0xaf3d76f1834a1d425780943c99ea8a608f8a93f9",
                        "0x00000000000000000000000000000000c2425be3658540dd8e2424cbf3c5c649",
                        "AAPL", "Apple Stock Token");
                RhjSnapshot.Token unknown = new RhjSnapshot.Token(4663,
                        "0x1111111111111111111111111111111111111111",
                        "0x0000000000000000000000000000000000000000000000000000000000000001",
                        "UNKNOWN", "Unknown Stock Token");
                catalog.publish(new RhjSnapshot(LocalDate.of(2026, 12, 21), List.of(aapl, unknown)));

                AssetPresentation stored = service.find(4663, aapl.contractAddress());
                AssetPresentation fallback = service.find(4663, unknown.contractAddress());

                assertEquals("Apple Inc.", stored.companyName());
                assertEquals("apple-graphite", stored.theme().id());
                assertEquals(AssetPresentation.QualityStatus.VERIFIED, stored.qualityStatus());
                assertEquals(AssetPresentation.ReviewStatus.APPROVED, stored.reviewStatus());
                assertEquals("SIMPLE_ICONS_CC0", stored.sourceName());
                assertEquals(AssetPresentation.QualityStatus.FALLBACK, fallback.qualityStatus());
                assertNull(fallback.logoSrc());

                try (Connection connection = target.getConnection();
                     PreparedStatement statement = connection.prepareStatement(
                             "UPDATE asset_presentation SET review_status = 'DRAFT' WHERE chain_id = 4663 AND contract_address = ?")) {
                    statement.setString(1, aapl.contractAddress());
                    statement.executeUpdate();
                }
                AssetPresentation draft = service.find(4663, aapl.contractAddress());
                assertEquals(AssetPresentation.QualityStatus.FALLBACK, draft.qualityStatus());
                assertEquals(AssetPresentation.ReviewStatus.RETIRED, draft.reviewStatus());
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
