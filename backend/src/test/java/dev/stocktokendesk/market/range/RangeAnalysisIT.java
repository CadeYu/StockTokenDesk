package dev.stocktokendesk.market.range;

import java.sql.Connection;
import java.sql.Statement;
import org.apache.ibatis.session.SqlSessionFactory;

import com.mysql.cj.jdbc.MysqlDataSource;
import dev.stocktokendesk.market.poolindex.PoolChain.Header;
import dev.stocktokendesk.market.poolindex.PoolChain.Swap;
import dev.stocktokendesk.market.poolindex.PoolLedger;
import dev.stocktokendesk.market.poolindex.PoolLedger.Gap;
import dev.stocktokendesk.storage.MapperSessions;
import java.math.BigInteger;
import java.util.List;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;

import static dev.stocktokendesk.market.range.RangeAnalysisService.Coverage.*;
import static dev.stocktokendesk.market.range.RangeAnalysisTest.*;
import static org.junit.jupiter.api.Assertions.*;

class RangeAnalysisIT {
    @Test void readsCommittedCoverageWhileWriterHoldsLock() throws Exception {
        MysqlDataSource db = new MysqlDataSource();
        String server = System.getenv("CATALOG_TEST_SERVER_URL");
        db.setURL(server);
        db.setUser(System.getenv("CATALOG_TEST_USER"));
        db.setPassword(System.getenv("CATALOG_TEST_PASSWORD"));
        String schema = "f10_test_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = db.getConnection(); Statement ddl = admin.createStatement()) {
            ddl.execute("CREATE DATABASE " + schema);
            try {
                db.setURL(server + schema);
                Flyway.configure().dataSource(db).target("3").load().migrate();
                try (Connection connection = db.getConnection(); Statement query = connection.createStatement()) {
                    query.executeUpdate("INSERT INTO v3_pool_block VALUES (4663, '" + RBLX + "', 9, '0x" + "aa".repeat(32) + "', 'legacy-parent')");
                }
                Flyway.configure().dataSource(db).load().migrate();
                SqlSessionFactory factory = MapperSessions.factory(db);
                SqlSessionTemplate template = new SqlSessionTemplate(factory);
                RangeAnalysisService api = new RangeAnalysisService(template.getMapper(RangeAnalysisMapper.class),
                        new TimeRangeResolver(template.getMapper(TimeRangeMapper.class)));
                try (PoolLedger.Session writer = new PoolLedger(db).open()) {
                    assertNull(writer.tip().timestamp());
                    String parent = "0x" + "aa".repeat(32), hash = "0x" + "bb".repeat(32);
                    writer.append(new Header(10, hash, parent, 1700000000L), List.of());
                    RangeAnalysisService.Report empty = api.analyze(4663, RBLX, 10, 10, "1", "2");
                    assertEquals(COMPLETE, empty.coverage());
                    assertEquals(0, empty.insideCount());
                    assertEquals(0, empty.outsideCount());
                    writer.append(new Header(11, "b11", hash, 1700000060L), List.of(new Swap(hash, 3, "{}", BigInteger.ONE, BigInteger.TEN.negate())));
                    RangeAnalysisService.Report partial = api.analyze(4663, RBLX, 8, 12, "1", "2");
                    assertEquals(PARTIAL, partial.coverage());
                    assertEquals(List.of(new Gap(8, 8), new Gap(12, 12)), partial.gaps());
                    assertEquals(3, partial.swaps().getFirst().logIndex());
                    assertNull(partial.insideCount());
                    assertNull(partial.outsideCount());
                    assertEquals(List.of(new Gap(10, 11)), api.analyze(4663, TTWO, 10, 11, "1", "2").gaps());
                    String start = "2023-11-15T06:14:20+08:00";
                    String end = "2023-11-14T22:14:20Z";
                    assertEquals(TIME_COVERAGE_UNKNOWN, api.analyzeTime(4663, RBLX, start, end, "1", "2").analysis().coverage());
                    writer.append(new Header(12, "c", "b11", 1700000060L), List.of());
                    writer.append(new Header(13, "d", "c", 1700000061L), List.of());
                    RangeAnalysisService.TimeReport timed = api.analyzeTime(4663, RBLX, start, end, "1", "2");
                    assertEquals(start, timed.fromTime());
                    assertEquals(end, timed.normalizedFromTime());
                    assertEquals(11L, timed.resolvedFromBlock());
                    assertEquals(12L, timed.resolvedToBlock());
                    assertEquals(api.analyze(4663, RBLX, 11, 12, "1", "2"), timed.analysis());
                    for (String edge : List.of("2023-11-14T22:13:19Z", "2023-11-14T22:14:22Z")) {
                        RangeAnalysisService.TimeReport unknown = api.analyzeTime(4663, RBLX, edge, edge, "1", "2");
                        assertEquals(TIME_COVERAGE_UNKNOWN, unknown.analysis().coverage());
                        assertNull(unknown.analysis().insideCount());
                    }
                    String between = "2023-11-14T22:13:30Z";
                    RangeAnalysisService.TimeReport noBlocks = api.analyzeTime(4663, RBLX, between, between, "1", "2");
                    assertEquals(COMPLETE, noBlocks.analysis().coverage());
                    assertNull(noBlocks.resolvedFromBlock());
                    assertEquals(0, noBlocks.analysis().insideCount());
                    try (Connection connection = db.getConnection(); Statement change = connection.createStatement()) {
                        change.executeUpdate("UPDATE v3_pool_block SET block_timestamp = NULL WHERE height = 12");
                        RangeAnalysisService.TimeReport unknown = api.analyzeTime(4663, RBLX, start, end, "1", "2");
                        assertEquals(TIME_COVERAGE_UNKNOWN, unknown.analysis().coverage());
                        assertNull(unknown.analysis().insideCount());
                    }
                    writer.beginReorg();
                    assertEquals(REORG_PENDING, api.analyzeTime(4663, RBLX, start, end, "1", "2").analysis().coverage());
                    RangeAnalysisService.Report pending = api.analyze(4663, RBLX, 10, 11, "1", "2");
                    assertEquals(REORG_PENDING, pending.coverage());
                    assertNull(pending.insideCount());
                    assertNull(pending.outsideCount());
                    assertEquals(List.of(new Gap(10, 11)), pending.gaps());
                    assertTrue(pending.swaps().isEmpty());
                    writer.rewind(10);
                    writer.finishReorg();
                    assertEquals(List.of(new Gap(11, 11)), api.analyze(4663, RBLX, 10, 11, "1", "2").gaps());
                }
            } finally {
                ddl.execute("DROP DATABASE " + schema);
            }
        }
    }
}
