package dev.stocktokendesk.catalog;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;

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
        MysqlDataSource db = new MysqlDataSource();
        db.setURL(java.util.Objects.requireNonNull(System.getenv("CATALOG_TEST_SERVER_URL")));
        db.setUser(System.getenv("CATALOG_TEST_USER"));
        db.setPassword(System.getenv("CATALOG_TEST_PASSWORD"));
        String schema = "f02_test_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = db.getConnection(); Statement ddl = admin.createStatement()) {
            ddl.execute("CREATE DATABASE " + schema);
            try {
                MysqlDataSource target = new MysqlDataSource();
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
        CatalogService service = new CatalogService(new CatalogDao(MapperSessions.factory(db)));
        assertTrue(service.latest().isEmpty());
        RhjSnapshot first = RhjSnapshot.read(RhjSnapshotTest.FIXTURE);
        CountDownLatch start = new CountDownLatch(1);
        long version;
        try (ExecutorService workers = Executors.newFixedThreadPool(2)) {
            List<Future<Long>> publishers = new java.util.ArrayList<>();
            for (int index = 0; index < 2; index++) {
                publishers.add(workers.submit(() -> {
                    start.await();
                    return service.publish(first);
                }));
            }
            start.countDown();
            version = publishers.getFirst().get(20, TimeUnit.SECONDS);
            assertEquals(version, publishers.getLast().get(20, TimeUnit.SECONDS));
        }
        assertEquals(first, new CatalogService(new CatalogDao(MapperSessions.factory(db))).latest().orElseThrow());
        RhjSnapshot.Token token = first.tokens().getFirst();
        LocalDate date = first.observedDate().plusDays(1);
        RhjSnapshot invalid = new RhjSnapshot(date, List.of(token, token));
        assertThrows(SQLException.class, () -> service.publish(invalid));
        assertEquals(first, service.latest().orElseThrow());
        try (Connection c = db.getConnection(); Statement q = c.createStatement(); ResultSet counts = q.executeQuery("""
                SELECT (SELECT COUNT(*) FROM catalog_snapshot), (SELECT COUNT(*) FROM catalog_snapshot_entry)
                """)) {
            assertTrue(counts.next());
            assertEquals(1, counts.getInt(1));
            assertEquals(205, counts.getInt(2));
        }
        RhjSnapshot next = new RhjSnapshot(date, List.of(token));
        assertNotEquals(version, service.publish(next));
        assertEquals(version, service.publish(new RhjSnapshot(first.observedDate(), first.tokens().reversed())));
        assertEquals(next, service.latest().orElseThrow());
        RhjSnapshot empty = new RhjSnapshot(date.plusDays(1), List.of());
        service.publish(empty);
        assertEquals(empty, service.latest().orElseThrow());
        assertEquals(CatalogSearch.Result.noMatch(empty.observedDate()), service.directory(""));
    }
}
