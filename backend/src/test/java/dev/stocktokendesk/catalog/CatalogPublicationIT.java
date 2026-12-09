package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.*;

import com.mysql.cj.jdbc.MysqlDataSource;
import dev.stocktokendesk.storage.MapperSessions;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

class CatalogPublicationIT {
    @Test void publishesOnlyCompleteSnapshotsAndReplaysSafely() throws Exception {
        var db = new MysqlDataSource();
        db.setURL(java.util.Objects.requireNonNull(System.getenv("CATALOG_TEST_SERVER_URL")));
        db.setUser(System.getenv("CATALOG_TEST_USER"));
        db.setPassword(System.getenv("CATALOG_TEST_PASSWORD"));
        String schema = "f02_test_" + UUID.randomUUID().toString().replace("-", "");
        try (var admin = db.getConnection(); var ddl = admin.createStatement()) {
            ddl.execute("CREATE DATABASE " + schema);
            try {
                var target = new MysqlDataSource();
                target.setURL(System.getenv("CATALOG_TEST_SERVER_URL") + schema);
                target.setUser(db.getUser());
                target.setPassword(System.getenv("CATALOG_TEST_PASSWORD"));
                Flyway.configure().dataSource(target).load().migrate();
                verifyPublication(target);
            } finally {
                ddl.execute("DROP DATABASE " + schema);
            }
        }
    }

    private void verifyPublication(MysqlDataSource db) throws Exception {
        var service = new CatalogService(new CatalogDao(MapperSessions.factory(db)));
        assertTrue(service.latest().isEmpty());
        var first = RhjSnapshot.read(RhjSnapshotTest.FIXTURE);
        var start = new CountDownLatch(1);
        long version;
        try (var workers = Executors.newFixedThreadPool(2)) {
            var publishers = java.util.stream.IntStream.range(0, 2).mapToObj(i -> workers.submit(() -> {
                start.await();
                return service.publish(first);
            })).toList();
            start.countDown();
            version = publishers.getFirst().get(20, TimeUnit.SECONDS);
            assertEquals(version, publishers.getLast().get(20, TimeUnit.SECONDS));
        }
        assertEquals(first, new CatalogService(new CatalogDao(MapperSessions.factory(db))).latest().orElseThrow());
        var token = first.tokens().getFirst();
        var date = first.observedDate().plusDays(1);
        var invalid = new RhjSnapshot(date, List.of(token, token));
        assertThrows(SQLException.class, () -> service.publish(invalid));
        assertEquals(first, service.latest().orElseThrow());
        try (var c = db.getConnection(); var q = c.createStatement(); var counts = q.executeQuery("""
                SELECT (SELECT COUNT(*) FROM catalog_snapshot), (SELECT COUNT(*) FROM catalog_snapshot_entry)
                """)) {
            assertTrue(counts.next());
            assertEquals(1, counts.getInt(1));
            assertEquals(205, counts.getInt(2));
        }
        var next = new RhjSnapshot(date, List.of(token));
        assertNotEquals(version, service.publish(next));
        assertEquals(version, service.publish(new RhjSnapshot(first.observedDate(), first.tokens().reversed())));
        assertEquals(next, service.latest().orElseThrow());
        var empty = new RhjSnapshot(date.plusDays(1), List.of());
        service.publish(empty);
        assertEquals(empty, service.latest().orElseThrow());
        assertEquals(CatalogSearch.Result.noMatch(empty.observedDate()), service.directory(""));
    }
}
