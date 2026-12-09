package dev.stocktokendesk.swapindex;

import java.sql.Connection;
import java.sql.Statement;
import org.springframework.http.ResponseEntity;

import com.mysql.cj.jdbc.MysqlDataSource;
import dev.stocktokendesk.market.poolindex.IndexedPool;
import dev.stocktokendesk.market.poolindex.PoolChain.Header;
import dev.stocktokendesk.market.poolindex.PoolChain.Swap;
import dev.stocktokendesk.market.poolindex.PoolLedger;
import java.math.BigInteger;
import java.util.List;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static dev.stocktokendesk.swapindex.SwapIndexStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class SwapIndexControllerIT {
    private static final String POOL = "0x2ef5945cd5664876b6481fdacfaa2942995a4da8";
    private static final String BLOCK = "0x" + "ab".repeat(32);
    private static final String TX = "0x" + "cd".repeat(32);
    private static final String OTHER = "0x" + "00".repeat(32);

    @Test void followsCommittedEvidenceAcrossLagAndReorg() throws Exception {
        String server = System.getenv("CATALOG_TEST_SERVER_URL");
        assertNotNull(server, "Set CATALOG_TEST_SERVER_URL to an isolated MySQL instance");
        MysqlDataSource db = new MysqlDataSource();
        db.setURL(server);
        db.setUser(System.getenv("CATALOG_TEST_USER"));
        db.setPassword(System.getenv("CATALOG_TEST_PASSWORD"));
        String schema = "f09_test_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = db.getConnection(); Statement ddl = admin.createStatement()) {
            ddl.execute("CREATE DATABASE " + schema);
            try {
                db.setURL(server + schema);
                Flyway.configure().dataSource(db).load().migrate();
                checkEvidence(db);
            } finally {
                ddl.execute("DROP DATABASE " + schema);
            }
        }
    }

    private void checkEvidence(MysqlDataSource db) throws Exception {
        PoolLedger ledger = new PoolLedger(db);
        SwapIndexController api = new SwapIndexController(new SwapIndexService(new org.mybatis.spring.SqlSessionTemplate(
                dev.stocktokendesk.storage.MapperSessions.factory(db)).getMapper(SwapIndexMapper.class)));
        assertEquals(UNKNOWN, status(api, 100, BLOCK, TX));
        try (PoolLedger.Session session = ledger.open()) {
            session.append(new Header(100, BLOCK, OTHER, 100L), List.of(
                    new Swap(TX, 0, "{}", BigInteger.ONE, BigInteger.TEN.negate())));
            assertEquals(INDEXED, status(api, 100, BLOCK, TX));
            assertEquals(AWAITING_INDEX, status(api, 101, BLOCK, TX));
        }
        ResponseEntity<SwapIndexController.Evidence> response = api.evidence(4663, "v3", POOL, 100, BLOCK, TX);
        assertEquals("no-store", response.getHeaders().getCacheControl());
        assertEquals(INDEXED, response.getBody().status());
        IndexedPool ttwo = IndexedPool.verified(4663, "0xd9ab4b7fae6dc2f7020134ec744a8f53ef3e5e24").orElseThrow();
        assertEquals(UNKNOWN, api.evidence(4663, "v3", ttwo.address(), 100, BLOCK, TX).getBody().status());
        try (PoolLedger.Session other = new PoolLedger(db, ttwo).open()) {
            other.append(new Header(100, BLOCK, OTHER, 100L), List.of(
                    new Swap(OTHER, 0, "{}", BigInteger.TEN, BigInteger.ONE.negate())));
        }
        assertEquals(INDEXED, api.evidence(4663, "v3", ttwo.address(), 100, BLOCK, OTHER).getBody().status());
        assertEquals(UNKNOWN, api.evidence(4663, "v3", ttwo.address(), 100, BLOCK, TX).getBody().status());
        assertEquals(UNKNOWN, status(api, 100, OTHER, TX));
        assertEquals(UNKNOWN, status(api, 100, BLOCK, OTHER));
        assertEquals(UNKNOWN, status(api, 99, BLOCK, TX));
        assertEquals(AWAITING_INDEX, status(api, 101, BLOCK, TX));
        assertEquals(UNKNOWN, api.evidence(4663, "v3", "0x" + "11".repeat(20), 101, BLOCK, TX).getBody().status());
        assertEquals(UNKNOWN, api.evidence(4663, "v4", POOL, 100, BLOCK, TX).getBody().status());
        assertEquals(UNKNOWN, api.evidence(1, "v3", POOL, 100, BLOCK, TX).getBody().status());
        assertThrows(ResponseStatusException.class, () -> status(api, 100, "0x1", TX));
        try (PoolLedger.Session session = ledger.open()) {
            session.beginReorg();
        }
        assertEquals(UNKNOWN, status(api, 100, BLOCK, TX));
        assertEquals(UNKNOWN, status(api, 101, BLOCK, TX));
        assertEquals(INDEXED, api.evidence(4663, "v3", ttwo.address(), 100, BLOCK, OTHER).getBody().status());
    }

    private SwapIndexStatus status(SwapIndexController api, long height, String block, String tx) {
        return api.evidence(4663, "v3", POOL, height, block, tx).getBody().status();
    }
}
