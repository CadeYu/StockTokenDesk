package dev.stocktokendesk.market.poolindex;

final class PoolIndexMessages {
    static String usage(String commands) {
        return "Usage: PoolIndexCli " + commands + " <fromBlock> <toBlock> [verifiedV3PoolAddress]";
    }

    private PoolIndexMessages() {
    }
}
