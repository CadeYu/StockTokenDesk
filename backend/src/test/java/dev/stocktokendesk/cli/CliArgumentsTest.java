package dev.stocktokendesk.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.stocktokendesk.catalog.CatalogCli;
import dev.stocktokendesk.market.poolindex.PoolIndexCli;
import org.junit.jupiter.api.Test;

class CliArgumentsTest {
    private static final String MARKER = "private-test-input";

    @Test
    void catalogRejectsUnknownCommandsAndWrongArityBeforeDispatch() {
        String usage = catalogUsage();
        assertTrue(usage.startsWith("Usage: CatalogCli company-profile-sec-sync | "));
        assertTrue(usage.contains("security-fund-review-batch <evidence.json>"));
        assertTrue(usage.contains("import <reconciliation.json> | latest | migrate"));
        assertTrue(usage.endsWith("presentation-review <chainId> <address> <status> <reviewer>"));
        assertEquals(usage, catalogUsage(MARKER));
        assertEquals(usage, catalogUsage("latest", MARKER));
        assertEquals(usage, catalogUsage("import"));
        assertEquals(usage, catalogUsage("import", MARKER, MARKER));
        assertEquals(usage, catalogUsage("security-fund-review-batch"));
        assertEquals(usage, catalogUsage("presentation-review", "4663", MARKER, "approved"));
    }

    @Test
    void reviewParsesChainAndStatusInsideTheRedactedBoundary() {
        IllegalStateException invalidChain = assertThrows(IllegalStateException.class, () -> CatalogCli.main(
                new String[]{"presentation-review", MARKER, "address", "draft", "operator"}));
        assertTrue(invalidChain.getMessage().startsWith("asset presentation review failed (NumberFormatException)"));
        assertFalse(invalidChain.getMessage().contains(MARKER));
        IllegalStateException invalidStatus = assertThrows(IllegalStateException.class, () -> CatalogCli.main(
                new String[]{"presentation-review", "4663", "address", MARKER, "operator"}));
        assertTrue(invalidStatus.getMessage().startsWith("asset presentation review failed (IllegalArgumentException)"));
        assertFalse(invalidStatus.getMessage().contains(MARKER));
    }

    @Test
    void poolAcceptsOnlyOneOptionalAddressAndRedactsInvalidBlockNumbers() {
        String usage = "Usage: PoolIndexCli scan|report <fromBlock> <toBlock> [verifiedV3PoolAddress]";
        assertEquals(usage, poolUsage());
        assertEquals(usage, poolUsage(MARKER, "1", "2"));
        assertEquals(usage, poolUsage("report", "1"));
        assertEquals(usage, poolUsage("scan", "1", "2", MARKER, MARKER));
        IllegalStateException invalidEnd = assertThrows(IllegalStateException.class, () -> PoolIndexCli.main(
                new String[]{"scan", "1", MARKER, "address"}));
        assertTrue(invalidEnd.getMessage().startsWith("pool scan failed (NumberFormatException)"));
        assertFalse(invalidEnd.getMessage().contains(MARKER));
    }

    private static String catalogUsage(String... args) {
        return assertThrows(IllegalArgumentException.class, () -> CatalogCli.main(args)).getMessage();
    }

    private static String poolUsage(String... args) {
        return assertThrows(IllegalArgumentException.class, () -> PoolIndexCli.main(args)).getMessage();
    }
}
