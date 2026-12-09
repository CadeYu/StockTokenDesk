package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RhjSnapshotTest {
    static final Path FIXTURE = Path.of("../docs/project/snapshots/2026-12-07-rhj-uniswap-stocks-address-reconciliation.json");

    @Test void includesBothRhjGroupsAndExcludesUniswapOnly() throws Exception {
        var snapshot = RhjSnapshot.read(FIXTURE);
        assertEquals(205, snapshot.tokens().size());
        var sets = new JsonMapper().readTree(FIXTURE.toFile()).path("sets");
        var addresses = snapshot.tokens().stream().map(RhjSnapshot.Token::contractAddress).toList();
        for (var group : java.util.List.of("presentInBoth", "rhjDirectoryOnly", "uniswapStocksCategoryOnly")) {
            for (var row : sets.path(group)) {
                assertEquals(!group.equals("uniswapStocksCategoryOnly"),
                        addresses.contains(row.path("contractAddress").asText().toLowerCase(java.util.Locale.ROOT)));
            }
        }
        assertEquals(snapshot, RhjSnapshot.read(FIXTURE));
    }

    @Test void rejectsDuplicateAddressAcrossGroups(@TempDir Path temp) throws Exception {
        var mapper = new JsonMapper();
        var root = mapper.readTree(FIXTURE.toFile());
        var sets = root.path("sets");
        ((ArrayNode) sets.path("rhjDirectoryOnly")).set(0, sets.path("presentInBoth").get(0));
        var file = temp.resolve("duplicate.json");
        mapper.writeValue(file.toFile(), root);
        assertTrue(assertThrows(IllegalArgumentException.class, () -> RhjSnapshot.read(file))
                .getMessage().startsWith("Duplicate token address"));
    }
}
