package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mysql.cj.jdbc.MysqlDataSource;
import dev.stocktokendesk.storage.MapperSessions;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.session.SqlSessionFactory;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;

class FinancialMetricPersistenceTest {
    @Test
    void returnsAnExplicitEmptySetUntilMetricsHaveVerifiedSourceEvidence() throws Exception {
        MysqlDataSource server = database();
        String schema = "f155_test_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = server.getConnection(); Statement ddl = admin.createStatement()) {
            ddl.execute("CREATE DATABASE " + schema);
            try {
                MysqlDataSource target = database(schema);
                Flyway.configure().dataSource(target).load().migrate();
                SqlSessionFactory factory = MapperSessions.factory(target);
                CatalogService catalog = new CatalogService(new CatalogDao(factory));
                FinancialMetricMapper mapper = new SqlSessionTemplate(factory).getMapper(FinancialMetricMapper.class);
                FinancialMetricService service = new FinancialMetricService(catalog, mapper);
                RhjSnapshot.Token aapl = new RhjSnapshot.Token(4663,
                        "0xaf3d76f1834a1d425780943c99ea8a608f8a93f9",
                        "0x00000000000000000000000000000000c2425be3658540dd8e2424cbf3c5c649",
                        "AAPL", "Apple Stock Token");
                catalog.publish(new RhjSnapshot(LocalDate.of(2026, 12, 21), List.of(aapl)));

                assertTrue(service.findAll(4663, aapl.contractAddress()).isEmpty());
            } finally {
                ddl.execute("DROP DATABASE " + schema);
            }
        }
    }

    @Test
    void upsertsReportedAndDerivedEvidenceWithoutDuplicatingAnObservation() throws Exception {
        MysqlDataSource server = database();
        String schema = "f155_test_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = server.getConnection(); Statement ddl = admin.createStatement()) {
            ddl.execute("CREATE DATABASE " + schema);
            try {
                MysqlDataSource target = database(schema);
                Flyway.configure().dataSource(target).load().migrate();
                SqlSessionFactory factory = MapperSessions.factory(target);
                FinancialMetricMapper mapper = new SqlSessionTemplate(factory).getMapper(FinancialMetricMapper.class);
                FinancialMetricObservation observation = new FinancialMetricObservation(4663,
                        "0xaf3d76f1834a1d425780943c99ea8a608f8a93f9",
                        FinancialMetricObservation.Metric.OPERATING_MARGIN, "14.8", "%",
                        LocalDate.of(2026, 7, 1), LocalDate.of(2026, 9, 30), "Q3", "SEC_COMPANY_FACTS",
                        FinancialMetricObservation.SourceType.DERIVED, "OperatingIncomeLoss/RevenueFromContractWithCustomerExcludingAssessedTax",
                        "0000320193-26-000026", "https://data.sec.gov/api/xbrl/companyfacts/CIK0000320193.json",
                        java.time.Instant.parse("2026-12-21T01:00:00Z"), FinancialMetricObservation.QualityStatus.VERIFIED);
                FinancialMetricPersistenceService persistence = new FinancialMetricPersistenceService(mapper);
                persistence.upsert(observation);
                persistence.upsert(observation);

                assertEquals(1, mapper.count(4663, observation.contractAddress()));
                FinancialMetricMapper.Row row = mapper.findAll(4663, observation.contractAddress()).getFirst();
                assertEquals(FinancialMetricObservation.SourceType.DERIVED, row.sourceType());
                assertEquals("0000320193-26-000026", row.accessionNumber());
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
