package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RhjSnapshotTest {
    static final Path FIXTURE = Path.of("../docs/project/snapshots/2026-12-07-rhj-uniswap-stocks-address-reconciliation.json");

    @Test void includesBothRhjGroupsAndExcludesUniswapOnly() throws Exception {
        RhjSnapshot snapshot = RhjSnapshot.read(FIXTURE);
        assertEquals(205, snapshot.tokens().size());
        JsonNode sets = new JsonMapper().readTree(FIXTURE.toFile()).path("sets");
        List<String> addresses = new java.util.ArrayList<>();
        for (RhjSnapshot.Token token : snapshot.tokens()) {
            addresses.add(token.contractAddress());
        }
        for (String group : java.util.List.of("presentInBoth", "rhjDirectoryOnly", "uniswapStocksCategoryOnly")) {
            for (JsonNode row : sets.path(group)) {
                assertEquals(!group.equals("uniswapStocksCategoryOnly"),
                        addresses.contains(row.path("contractAddress").asText().toLowerCase(java.util.Locale.ROOT)));
            }
        }
        assertEquals(snapshot, RhjSnapshot.read(FIXTURE));
    }

    @Test void rejectsDuplicateAddressAcrossGroups(@TempDir Path temp) throws Exception {
        JsonMapper mapper = new JsonMapper();
        JsonNode root = mapper.readTree(FIXTURE.toFile());
        JsonNode sets = root.path("sets");
        ((ArrayNode) sets.path("rhjDirectoryOnly")).set(0, sets.path("presentInBoth").get(0));
        Path file = temp.resolve("duplicate.json");
        mapper.writeValue(file.toFile(), root);
        assertTrue(assertThrows(IllegalArgumentException.class, () -> RhjSnapshot.read(file))
                .getMessage().startsWith("Duplicate token address"));
    }
}
