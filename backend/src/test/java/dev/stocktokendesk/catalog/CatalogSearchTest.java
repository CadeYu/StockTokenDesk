package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.*;

import com.mysql.cj.jdbc.MysqlDataSource;
import dev.stocktokendesk.storage.MapperSessions;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

class CatalogSearchTest {
    @Test void returnsExactTickerFirstAndMarksMappingReviewRequired() throws Exception {
        var db = database();
        String schema = "f03_test_" + UUID.randomUUID().toString().replace("-", "");
        try (var admin = db.getConnection(); var ddl = admin.createStatement()) {
            ddl.execute("CREATE DATABASE " + schema);
            try {
                var target = database(schema);
                Flyway.configure().dataSource(target).load().migrate();
                var service = new CatalogService(new CatalogDao(MapperSessions.factory(target)));
                var snapshot = RhjSnapshot.read(RhjSnapshotTest.FIXTURE);
                assertEquals(CatalogSearch.Status.NO_SNAPSHOT, service.directory("").status());
                service.publish(snapshot);
                assertEquals(snapshot.tokens().size(), service.directory("  ").candidates().size());
                for (String literal : java.util.List.of("%", "_")) {
                    var empty = service.directory(literal);
                    assertEquals(CatalogSearch.Status.NO_MATCH, empty.status());
                    assertEquals(snapshot.observedDate(), empty.observedDate());
                }
                var result = service.directory("  RbLx  ");
                assertEquals(CatalogSearch.Status.FOUND, result.status());
                var rblx = result.candidates().getFirst();
                assertEquals("RBLX", rblx.ticker());
                assertEquals(java.util.List.of(rblx), service.token(rblx.chainId(), rblx.contractAddress()).candidates());
                assertEquals(CatalogSearch.Status.NO_MATCH, service.token(1, rblx.contractAddress()).status());
                assertEquals(CatalogSearch.MappingStatus.REVIEW_REQUIRED,
                        result.candidates().getFirst().mappingStatus());
                assertEquals(snapshot.observedDate(), result.observedDate());
                assertTrue(service.directory("does-not-exist").candidates().isEmpty());
                var changed = new java.util.ArrayList<>(snapshot.tokens());
                int index = java.util.stream.IntStream.range(0, changed.size())
                        .filter(i -> changed.get(i).ticker().equals("RBLX")).findFirst().orElseThrow();
                var original = changed.get(index);
                changed.set(index, new RhjSnapshot.Token(original.chainId(), original.contractAddress(), original.rhjUid(), "ZZZ", original.tokenName()));
                service.publish(new RhjSnapshot(snapshot.observedDate().plusDays(1), changed));
                assertTrue(service.directory("rblx").candidates().isEmpty());
                assertEquals("ZZZ", service.directory("zzz").candidates().getFirst().ticker());
            } finally {
                ddl.execute("DROP DATABASE " + schema);
            }
        }
    }

    private static MysqlDataSource database() {
        var db = new MysqlDataSource();
        db.setURL(System.getenv().getOrDefault("CATALOG_TEST_SERVER_URL", "jdbc:mysql://127.0.0.1:33762/"));
        db.setUser(System.getenv().getOrDefault("CATALOG_TEST_USER", "root"));
        db.setPassword(System.getenv().getOrDefault("CATALOG_TEST_PASSWORD", ""));
        return db;
    }

    private static MysqlDataSource database(String schema) {
        var db = database();
        db.setURL(database().getUrl() + schema);
        return db;
    }
}
