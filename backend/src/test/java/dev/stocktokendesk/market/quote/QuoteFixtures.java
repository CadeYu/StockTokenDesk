package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.RobinhoodChain;

public final class QuoteFixtures {
    public static final int CHAIN_ID = RobinhoodChain.MAINNET_ID;
    public static final String USDG = "0x5fc5360d0400a0fd4f2af552add042d716f1d168";
    public static final String RBLX = "0xf0c4bf4c582cb3836e98394b1d4e7b7281101be8";
    public static final String V3_POOL = "0x2ef5945cd5664876b6481fdacfaa2942995a4da8";
    public static final String V4_POOL = "0x8e0915e4860ad0426dd2f740f44cf6f4f675ae8c9f6a0ad42e323aba809a6149";
    public static final int V4_TICK_SPACING = 100;

    private QuoteFixtures() {
    }
}
