package dev.stocktokendesk.market.poolindex;

import dev.stocktokendesk.cli.CliDiagnostics;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.stocktokendesk.storage.ProjectDatabase;
import dev.stocktokendesk.market.rpc.MarketRpcEnvironment;
import java.net.URI;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

public final class PoolIndexCli {
    private static final int REQUIRED_ARGUMENT_COUNT = 3;
    private static final int MAXIMUM_ARGUMENT_COUNT = 4;
    private static final int OPTIONAL_POOL_ARGUMENT_INDEX = 3;
    private static final String USAGE = "Usage: PoolIndexCli scan|report <fromBlock> <toBlock> [verifiedV3PoolAddress]";
    private enum Command {
        SCAN("scan"),
        REPORT("report");

        private final String value;

        Command(String value) {
            this.value = value;
        }

        private static Command parse(String value) {
            for (Command command : values()) {
                if (command.value.equals(value)) return command;
            }
            return null;
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length < REQUIRED_ARGUMENT_COUNT || args.length > MAXIMUM_ARGUMENT_COUNT) {
            throw new IllegalArgumentException(USAGE);
        }
        Command command = Command.parse(args[0]);
        if (command == null) {
            throw new IllegalArgumentException(USAGE);
        }
        CliDiagnostics.run("pool " + command.value, () -> execute(args, command));
    }

    private static void execute(String[] args, Command command) throws Exception {
        long from = Long.parseLong(args[1]);
        long to = Long.parseLong(args[2]);
        PoolScanner.requireWindow(from, to);
        String address = args.length == REQUIRED_ARGUMENT_COUNT
                ? IndexedPool.RBLX_USDG_V3.address() : args[OPTIONAL_POOL_ARGUMENT_INDEX];
        IndexedPool pool = IndexedPool.verified(MAINNET_ID, address)
                .orElseThrow(() -> new IllegalArgumentException("Unknown verified v3 pool"));
        PoolLedger ledger = new PoolLedger(ProjectDatabase.fromEnvironment(), pool);
        if (command == Command.SCAN) {
            String endpoint = System.getenv(MarketRpcEnvironment.ROBINHOOD_RPC_URL);
            if (endpoint == null) throw new IllegalArgumentException("Missing " + MarketRpcEnvironment.ROBINHOOD_RPC_URL);
            new PoolScanner(new UniswapV3PoolRpc(URI.create(endpoint), pool), ledger).scan(from, to);
        }
        try (PoolLedger.Session session = ledger.open()) {
            System.out.println(new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(session.report(from, to)));
        }
    }
}
