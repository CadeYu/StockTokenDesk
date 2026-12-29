package dev.stocktokendesk.catalog;

import dev.stocktokendesk.chain.AbiHexFormat;
import dev.stocktokendesk.chain.EvmAddressFormat;
import dev.stocktokendesk.cli.CliDiagnostics;
import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Local reader for the versioned address reconciliation research fixture. */
public record RhjSnapshot(LocalDate observedDate, List<Token> tokens) {
    private static final int SNAPSHOT_SCHEMA_VERSION = 1;
    private static final int SNAPSHOT_FILE_ARGUMENT_COUNT = 1;
    public record Token(int chainId, String contractAddress, String rhjUid, String ticker, String tokenName) {}

    public RhjSnapshot {
        tokens = List.copyOf(tokens);
    }

    static RhjSnapshot read(Path file) throws IOException {
        JsonMapper mapper = JsonMapper.builder().enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY,
                DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
        JsonNode root = mapper.readTree(file.toFile());
        require(root != null && root.isObject(), "Expected a reconciliation snapshot");
        require(integer(root, "schemaVersion") == SNAPSHOT_SCHEMA_VERSION, "Unsupported reconciliation schema");
        int chain = integer(root, "chainId");
        require(chain == MAINNET_ID, "Unexpected snapshot chain");
        LocalDate date = LocalDate.parse(text(root, "snapshotDate"));
        ArrayList<Token> tokens = new ArrayList<Token>();
        HashSet<String> addresses = new HashSet<String>();
        for (String group : List.of("presentInBoth", "rhjDirectoryOnly")) {
            JsonNode rows = root.path("sets").path(group);
            require(rows.isArray(), "Missing group: " + group);
            for (JsonNode row : rows) {
                require(integer(row, "chainId") == chain, "Unexpected token chain");
                String address = hex(row, "contractAddress", EvmAddressFormat.ADDRESS_HEX_LENGTH);
                require(addresses.add(address), "Duplicate token address: " + address);
                tokens.add(new Token(chain, address, hex(row, "rhjUid", AbiHexFormat.WORD_HEX_LENGTH), text(row, "ticker"), text(row, "tokenName")));
            }
        }
        require(tokens.size() == integer(root.path("counts"), "rhjDirectory"), "RHJ record count mismatch");
        return new RhjSnapshot(date, tokens);
    }

    private static String hex(JsonNode row, String name, int length) {
        String value = text(row, name);
        require(value.matches(EvmAddressFormat.PREFIX + "[0-9a-fA-F]{" + length + "}"), "Invalid " + name);
        return value.toLowerCase(Locale.ROOT);
    }

    private static int integer(JsonNode row, String name) {
        JsonNode field = row.path(name);
        require(field.isIntegralNumber() && field.canConvertToInt(), "Invalid " + name);
        return field.intValue();
    }

    private static String text(JsonNode row, String name) {
        JsonNode field = row.path(name);
        require(field.isTextual() && !field.textValue().isBlank(), "Missing " + name);
        return field.textValue();
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException(message);
    }

    public static void main(String[] args) throws IOException {
        require(args.length == SNAPSHOT_FILE_ARGUMENT_COUNT, "Usage: RhjSnapshot <reconciliation.json>");
        CliDiagnostics.run("snapshot read", () -> {
            RhjSnapshot snapshot = read(Path.of(args[0]));
            System.out.printf("RHJ discovery snapshot %s: %d tokens%n", snapshot.observedDate(), snapshot.tokens().size());
        });
    }
}
