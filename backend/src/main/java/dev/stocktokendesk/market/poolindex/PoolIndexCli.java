package dev.stocktokendesk.market.poolindex;

import dev.stocktokendesk.cli.CliDiagnostics;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.stocktokendesk.storage.ProjectDatabase;
import java.net.URI;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

public final class PoolIndexCli {
    public static void main(String[] args) throws Exception {
        if ((args.length != 3 && args.length != 4) || !(args[0].equals("scan") || args[0].equals("report"))) {
            throw new IllegalArgumentException("Usage: PoolIndexCli scan|report <fromBlock> <toBlock> [verifiedV3PoolAddress]");
        }
        CliDiagnostics.run("pool " + args[0], () -> execute(args));
    }

    private static void execute(String[] args) throws Exception {
        long from = Long.parseLong(args[1]);
        long to = Long.parseLong(args[2]);
        PoolScanner.requireWindow(from, to);
        String address = args.length == 3 ? IndexedPool.RBLX_USDG_V3.address() : args[3];
        IndexedPool pool = IndexedPool.verified(MAINNET_ID, address)
                .orElseThrow(() -> new IllegalArgumentException("Unknown verified v3 pool"));
        PoolLedger ledger = new PoolLedger(ProjectDatabase.fromEnvironment(), pool);
        if (args[0].equals("scan")) {
            String endpoint = System.getenv("ROBINHOOD_RPC_URL");
            if (endpoint == null) throw new IllegalArgumentException("Missing ROBINHOOD_RPC_URL");
            new PoolScanner(new UniswapV3PoolRpc(URI.create(endpoint), pool), ledger).scan(from, to);
        }
        try (PoolLedger.Session session = ledger.open()) {
            System.out.println(new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(session.report(from, to)));
        }
    }
}
