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
    private static final String SCHEMA_VERSION_FIELD = "schemaVersion";
    private static final String CHAIN_ID_FIELD = "chainId";
    private static final String SNAPSHOT_DATE_FIELD = "snapshotDate";
    private static final String SETS_FIELD = "sets";
    private static final String COUNTS_FIELD = "counts";
    private static final String RHJ_DIRECTORY_COUNT_FIELD = "rhjDirectory";
    private static final String CONTRACT_ADDRESS_FIELD = "contractAddress";
    private static final String RHJ_UID_FIELD = "rhjUid";
    private static final String TICKER_FIELD = "ticker";
    private static final String TOKEN_NAME_FIELD = "tokenName";

    private enum IncludedGroup {
        PRESENT_IN_BOTH("presentInBoth"),
        RHJ_DIRECTORY_ONLY("rhjDirectoryOnly");

        private final String wireName;

        IncludedGroup(String wireName) {
            this.wireName = wireName;
        }
    }

    public record Token(int chainId, String contractAddress, String rhjUid, String ticker, String tokenName) {}

    public RhjSnapshot {
        tokens = List.copyOf(tokens);
    }

    static RhjSnapshot read(Path file) throws IOException {
        JsonMapper mapper = JsonMapper.builder().enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY,
                DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
        JsonNode root = mapper.readTree(file.toFile());
        require(root != null && root.isObject(), RhjSnapshotMessages.EXPECTED_SNAPSHOT);
        require(integer(root, SCHEMA_VERSION_FIELD) == SNAPSHOT_SCHEMA_VERSION, RhjSnapshotMessages.UNSUPPORTED_SCHEMA);
        int chain = integer(root, CHAIN_ID_FIELD);
        require(chain == MAINNET_ID, RhjSnapshotMessages.UNEXPECTED_CHAIN);
        LocalDate date = LocalDate.parse(text(root, SNAPSHOT_DATE_FIELD));
        ArrayList<Token> tokens = new ArrayList<Token>();
        HashSet<String> addresses = new HashSet<String>();
        for (IncludedGroup group : IncludedGroup.values()) {
            JsonNode rows = root.path(SETS_FIELD).path(group.wireName);
            require(rows.isArray(), RhjSnapshotMessages.missingGroup(group.name()));
            for (JsonNode row : rows) {
                require(integer(row, CHAIN_ID_FIELD) == chain, RhjSnapshotMessages.UNEXPECTED_TOKEN_CHAIN);
                String address = hex(row, CONTRACT_ADDRESS_FIELD, EvmAddressFormat.ADDRESS_HEX_LENGTH);
                require(addresses.add(address), RhjSnapshotMessages.duplicateTokenAddress(address));
                tokens.add(new Token(chain, address, hex(row, RHJ_UID_FIELD, AbiHexFormat.WORD_HEX_LENGTH), text(row, TICKER_FIELD), text(row, TOKEN_NAME_FIELD)));
            }
        }
        require(tokens.size() == integer(root.path(COUNTS_FIELD), RHJ_DIRECTORY_COUNT_FIELD), RhjSnapshotMessages.RECORD_COUNT_MISMATCH);
        return new RhjSnapshot(date, tokens);
    }

    private static String hex(JsonNode row, String name, int length) {
        String value = text(row, name);
        require(value.matches(EvmAddressFormat.PREFIX + "[0-9a-fA-F]{" + length + "}"), RhjSnapshotMessages.invalidField(name));
        return value.toLowerCase(Locale.ROOT);
    }

    private static int integer(JsonNode row, String name) {
        JsonNode field = row.path(name);
        require(field.isIntegralNumber() && field.canConvertToInt(), RhjSnapshotMessages.invalidField(name));
        return field.intValue();
    }

    private static String text(JsonNode row, String name) {
        JsonNode field = row.path(name);
        require(field.isTextual() && !field.textValue().isBlank(), RhjSnapshotMessages.missingField(name));
        return field.textValue();
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException(message);
    }

    public static void main(String[] args) throws IOException {
        require(args.length == SNAPSHOT_FILE_ARGUMENT_COUNT, RhjSnapshotMessages.USAGE);
        CliDiagnostics.run("snapshot read", () -> {
            RhjSnapshot snapshot = read(Path.of(args[0]));
            System.out.printf("RHJ discovery snapshot %s: %d tokens%n", snapshot.observedDate(), snapshot.tokens().size());
        });
    }
}
