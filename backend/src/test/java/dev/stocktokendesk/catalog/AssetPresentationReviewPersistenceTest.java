package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.mysql.cj.jdbc.MysqlDataSource;
import dev.stocktokendesk.storage.MapperSessions;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Clock;
import java.util.UUID;
import org.apache.ibatis.session.SqlSessionFactory;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

class AssetPresentationReviewPersistenceTest {
    @Test
    void writesAnAppendOnlyEventAndChangesThePublicReviewStateAtomically() throws Exception {
        MysqlDataSource server = database();
        String schema = "f166_test_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = server.getConnection(); Statement ddl = admin.createStatement()) {
            ddl.execute("CREATE DATABASE " + schema);
            try {
                MysqlDataSource target = database(schema);
                Flyway.configure().dataSource(target).load().migrate();
                insertDraftPresentation(target);
                SqlSessionFactory factory = MapperSessions.factory(target);
                AssetPresentationReviewMapper mapper = new org.mybatis.spring.SqlSessionTemplate(factory)
                        .getMapper(AssetPresentationReviewMapper.class);
                AssetPresentationReviewService service = new AssetPresentationReviewService(mapper,
                        new TransactionTemplate(new DataSourceTransactionManager(target)), Clock.systemUTC(), "test-token");

                AssetPresentationReview approved = service.review(4663, address(),
                        AssetPresentation.ReviewStatus.APPROVED, "reviewer@test", "Evidence checked.");

                assertEquals(AssetPresentation.ReviewStatus.APPROVED, approved.reviewStatus());
                assertEquals(1, approved.events().size());
                assertEquals("DRAFT", approved.events().getFirst().previousStatus());
                assertEquals(AssetPresentation.ReviewStatus.APPROVED, approved.events().getFirst().nextStatus());
                assertEquals("Evidence checked.", approved.events().getFirst().reason());
                assertThrows(ResponseStatusException.class, () -> service.review(4663, address(),
                        AssetPresentation.ReviewStatus.DRAFT, "reviewer@test", "Skipping approval gate."));
            } finally {
                ddl.execute("DROP DATABASE " + schema);
            }
        }
    }

    private static void insertDraftPresentation(MysqlDataSource database) throws Exception {
        String sql = "INSERT INTO asset_presentation "
                + "(chain_id, contract_address, ticker, company_name, exchange_name, sector, summary, motif, "
                + "logo_src, theme_json, filing_label, quality_status, review_status) "
                + "VALUES (4663, ?, 'TEST', 'Test Company', 'NASDAQ: TEST', 'Technology', 'Summary', "
                + "'TEST', NULL, JSON_OBJECT('id', 'test'), 'Not connected', 'VERIFIED', 'DRAFT')";
        try (Connection connection = database.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, address());
            statement.executeUpdate();
        }
    }

    private static String address() {
        return "0x1111111111111111111111111111111111111111";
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
