package dev.stocktokendesk.chain;

public final class ChainIdFormat {
    public static final int MIN_CHAIN_ID = 1;

    private ChainIdFormat() {
    }

    public static boolean isValid(int chainId) {
        return chainId >= MIN_CHAIN_ID;
    }
}
