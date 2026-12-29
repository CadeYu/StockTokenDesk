package dev.stocktokendesk.market.poolindex;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.stocktokendesk.cli.CliDiagnostics;
import dev.stocktokendesk.market.rpc.MarketRpcEnvironment;
import dev.stocktokendesk.storage.ProjectDatabase;
import java.net.URI;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

public final class PoolIndexCli {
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
            throw usage();
        }

        private static String commandUsage() {
            StringBuilder usage = new StringBuilder();
            for (Command command : values()) {
                if (!usage.isEmpty()) usage.append("|");
                usage.append(command.value);
            }
            return usage.toString();
        }

        private static IllegalArgumentException usage() {
            String commands = commandUsage();
            return new IllegalArgumentException("Usage: PoolIndexCli " + commands
                    + " <fromBlock> <toBlock> [verifiedV3PoolAddress]");
        }
    }

    public static void main(String[] args) throws Exception {
        Deque<String> arguments = new ArrayDeque<>(Arrays.asList(args));
        Command command = Command.parse(arguments.pollFirst());
        String fromBlock = arguments.pollFirst();
        String toBlock = arguments.pollFirst();
        String address = arguments.isEmpty() ? IndexedPool.RBLX_USDG_V3.address() : arguments.removeFirst();
        if (fromBlock == null || toBlock == null || !arguments.isEmpty()) throw Command.usage();
        CliDiagnostics.run("pool " + command.value, () -> execute(command, fromBlock, toBlock, address));
    }

    private static void execute(Command command, String fromBlock, String toBlock, String address) throws Exception {
        long from = Long.parseLong(fromBlock);
        long to = Long.parseLong(toBlock);
        PoolScanner.requireWindow(from, to);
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
