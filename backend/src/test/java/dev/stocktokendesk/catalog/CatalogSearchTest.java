package dev.stocktokendesk.catalog;

import java.sql.Connection;
import java.sql.Statement;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

import com.mysql.cj.jdbc.MysqlDataSource;
import dev.stocktokendesk.storage.MapperSessions;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class CatalogSearchTest {
    @Test void returnsExactTickerFirstAndUsesSecurityMappingStatus() throws Exception {
        MysqlDataSource db = database();
        String schema = "f03_test_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = db.getConnection(); Statement ddl = admin.createStatement()) {
            ddl.execute("CREATE DATABASE " + schema);
            try {
                MysqlDataSource target = database(schema);
                Flyway.configure().dataSource(target).load().migrate();
                CatalogService service = new CatalogService(new CatalogDao(MapperSessions.factory(target)));
                RhjSnapshot snapshot = RhjSnapshot.read(RhjSnapshotTest.FIXTURE);
                assertEquals(CatalogSearch.Status.NO_SNAPSHOT, service.directory("").status());
                RhjSnapshot.Token first = snapshot.tokens().getFirst();
                assertEquals(HttpStatus.SERVICE_UNAVAILABLE, assertThrows(ResponseStatusException.class,
                        () -> service.requireToken(first.chainId(), first.contractAddress())).getStatusCode());
                service.publish(snapshot);
                assertEquals(snapshot.tokens().size(), service.directory("  ").candidates().size());
                for (String literal : java.util.List.of("%", "_")) {
                    CatalogSearch.Result empty = service.directory(literal);
                    assertEquals(CatalogSearch.Status.NO_MATCH, empty.status());
                    assertEquals(snapshot.observedDate(), empty.observedDate());
                }
                CatalogSearch.Result result = service.directory("  RbLx  ");
                assertEquals(CatalogSearch.Status.FOUND, result.status());
                CatalogSearch.Candidate rblx = result.candidates().getFirst();
                assertEquals("RBLX", rblx.ticker());
                assertEquals(rblx, service.requireToken(rblx.chainId(), rblx.contractAddress()));
                assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                        () -> service.requireToken(1, rblx.contractAddress())).getStatusCode());
                assertEquals(java.util.List.of(rblx), service.token(rblx.chainId(), rblx.contractAddress()).candidates());
                String mixedCaseAddress = "0x" + rblx.contractAddress().substring(2).toUpperCase(java.util.Locale.ROOT);
                assertEquals(java.util.List.of(rblx), service.token(rblx.chainId(), mixedCaseAddress).candidates());
                assertEquals(CatalogSearch.Status.NO_MATCH, service.token(1, rblx.contractAddress()).status());
                assertEquals(CatalogSearch.MappingStatus.VERIFIED,
                        result.candidates().getFirst().mappingStatus());
                RhjSnapshot.Token unmapped = null;
                for (RhjSnapshot.Token token : snapshot.tokens()) {
                    if (!java.util.Set.of(
                            "0xaf3d76f1834a1d425780943c99ea8a608f8a93f9",
                            "0xf0c4bf4c582cb3836e98394b1d4e7b7281101be8",
                            "0x5e81213613b6b86eab4c6c50d718d34359459786")
                            .contains(token.contractAddress())) {
                        unmapped = token;
                        break;
                    }
                }
                if (unmapped == null) throw new AssertionError("Expected an unmapped token");
                assertEquals(CatalogSearch.MappingStatus.REVIEW_REQUIRED,
                        service.requireToken(unmapped.chainId(), unmapped.contractAddress()).mappingStatus());
                assertEquals(snapshot.observedDate(), result.observedDate());
                assertTrue(service.directory("does-not-exist").candidates().isEmpty());
                ArrayList<RhjSnapshot.Token> changed = new java.util.ArrayList<>(snapshot.tokens());
                int index = -1;
                for (int candidateIndex = 0; candidateIndex < changed.size(); candidateIndex++) {
                    if (changed.get(candidateIndex).ticker().equals("RBLX")) {
                        index = candidateIndex;
                        break;
                    }
                }
                if (index < 0) throw new AssertionError("Expected RBLX token");
                RhjSnapshot.Token original = changed.get(index);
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
        MysqlDataSource db = new MysqlDataSource();
        db.setURL(System.getenv().getOrDefault("CATALOG_TEST_SERVER_URL", "jdbc:mysql://127.0.0.1:33762/"));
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
